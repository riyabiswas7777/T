package ayx.whatsapp

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import android.view.Gravity
import android.view.WindowManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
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
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Collections
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.ViewModule
import androidx.compose.material.icons.filled.Mic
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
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

// Shared bounded thumbnail cache: instant 0ms scroll/expand/StatusEditor redraws and capped RAM.
internal object MediaThumbCache {
    private val cache = LruCache<String, ImageBitmap>(120)

    fun get(key: String): ImageBitmap? = synchronized(cache) { cache.get(key) }

    fun getAnyForUri(uri: Uri): ImageBitmap? = synchronized(cache) {
        val prefix = "$uri@"
        val snap = cache.snapshot()
        snap.entries.firstOrNull { it.key.startsWith(prefix) }?.value
    }

    fun put(key: String, bmp: ImageBitmap) {
        synchronized(cache) { cache.put(key, bmp) }
    }
}

private val SheetExitEasing = CubicBezierEasing(0.32f, 0f, 0.2f, 1f)

private fun fmtDur(ms: Long): String {
    val s = (ms / 1000L).coerceAtLeast(0L)
    return "${s / 60}:${(s % 60).toString().padStart(2, '0')}"
}

private suspend fun loadMediaCatalog(ctx: Context): MediaCatalog = withContext(Dispatchers.IO) {
    val out = ArrayList<PickerMedia>(256)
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
            while (c.moveToNext() && out.size < 600) {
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
            while (c.moveToNext() && vCount < 300) {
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
private fun MediaThumbImage(uri: Uri, modifier: Modifier = Modifier, px: Int = 256, contentScale: ContentScale = ContentScale.Crop) {
    val ctx = LocalContext.current
    val cacheKey = "$uri@$px"
    var thumb by remember(cacheKey) { mutableStateOf(MediaThumbCache.get(cacheKey)) }
    LaunchedEffect(cacheKey) {
        if (thumb != null) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                if (Build.VERSION.SDK_INT >= 29) {
                    ctx.contentResolver.loadThumbnail(uri, Size(px, px), null)?.asImageBitmap()
                } else {
                    val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                    ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, opts)?.asImageBitmap() }
                }
            }.getOrNull()
        }
        if (loaded != null) {
            MediaThumbCache.put(cacheKey, loaded)
            thumb = loaded
        }
    }
    if (thumb != null) {
        Image(thumb!!, null, modifier = modifier, contentScale = contentScale)
    } else {
        Box(modifier.background(Color(0xFF1A1D22)))
    }
}

@Composable
private fun MediaGridCell(
    item: PickerMedia,
    selectedIndex: Int,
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
        animationSpec = spring(dampingRatio = 0.74f, stiffness = 500f),
        label = "cellSc",
    )
    val badgeScale by animateFloatAsState(
        targetValue = if (selectedIndex > 0) 1.05f else 1f,
        animationSpec = spring(dampingRatio = 0.60f, stiffness = 540f),
        label = "badgeSc",
    )
    val accent = MaterialTheme.colorScheme.primary
    val corner = if (selectedIndex > 0) 10.dp else 4.dp

    Box(
        Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(corner))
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
                .clip(RoundedCornerShape(corner)),
        )
        if (selectedIndex > 0) {
            Box(
                Modifier
                    .fillMaxSize()
                    .border(2.dp, accent, RoundedCornerShape(corner)),
            )
        }
        if (item.isVideo) {
            Box(
                Modifier
                    .align(Alignment.TopStart)
                    .padding(5.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.Black.copy(alpha = 0.64f))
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
        if (!singlePickMode) {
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
                        onClick = onToggleSelect,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (selectedIndex > 0) {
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

@Composable
private fun GalleryHeaderBar(
    albumTitle: String,
    menuExpanded: Boolean,
    hasCatalog: Boolean,
    onBack: () -> Unit,
    onToggleAlbums: () -> Unit,
    onToggleSearch: () -> Unit,
    onCamera: (() -> Unit)?,
    onSystemPicker: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    var overflowOpen by remember { mutableStateOf(false) }
    val dropArrowRot by animateFloatAsState(if (menuExpanded) 180f else 0f, tween(200), label = "arrowRot")
    Row(
        modifier
            .fillMaxWidth()
            .height(58.dp)
            .padding(horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back", tint = Color.White)
        }
        Row(
            Modifier
                .clip(RoundedCornerShape(16.dp))
                .clickable { if (hasCatalog) onToggleAlbums() }
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                albumTitle,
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
        IconButton(onClick = onToggleSearch) {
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
}

@Composable
private fun AlbumDropdownOverlay(
    visible: Boolean,
    albums: List<MediaAlbum>,
    activeAlbumId: String,
    searchOpen: Boolean,
    searchQuery: String,
    topPadding: androidx.compose.ui.unit.Dp,
    onSearchChange: (String) -> Unit,
    onSelectAlbum: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    androidx.compose.animation.AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(170)) + scaleIn(
            animationSpec = spring(dampingRatio = 0.80f, stiffness = 460f),
            initialScale = 0.91f,
            transformOrigin = TransformOrigin(0.22f, 0f),
        ),
        exit = fadeOut(tween(140)) + scaleOut(
            animationSpec = tween(140),
            targetScale = 0.93f,
            transformOrigin = TransformOrigin(0.22f, 0f),
        ),
        modifier = Modifier.fillMaxSize(),
    ) {
        Box(
            Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.34f))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss),
        ) {
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = Color(0xF01B1D23),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.12f)),
                shadowElevation = 22.dp,
                modifier = Modifier
                    .padding(start = 52.dp, end = 64.dp, top = topPadding + 54.dp, bottom = 28.dp)
                    .fillMaxWidth()
                    .heightIn(max = 600.dp)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            ) {
                Column(Modifier.fillMaxWidth()) {
                    if (searchOpen) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = onSearchChange,
                            placeholder = { Text(Lang.t("Search albums…"), color = Color.White.copy(alpha = 0.5f)) },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth().padding(10.dp),
                        )
                    }
                    LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                        items(albums, key = { it.id }) { album ->
                            val isSel = album.id == activeAlbumId
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectAlbum(album.id) }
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

/**
 * Full-height rounded bottom-sheet Status Picker (handle, 3-column grid, and
 * floating bottom pill dock — NO "All media" full-screen bar).
 *
 * Kata-sheet fix: the sheet height is a FIXED dp derived from the screen
 * configuration (screen height minus the status-bar inset), never from the
 * Dialog window's measured maxHeight. The old `height(maxHeight * 0.60f)`
 * depended on when the dialog window finished resizing to MATCH_PARENT, so
 * on some opens the sheet settled at a partial ("aadha kata") height with the
 * status list peeking above it and the grid clipped. Entry translation also
 * uses that same fixed height from the first frame (no guessed 1200px), the
 * scale origin is the bottom edge, and the entry tween always snaps to rest.
 *
 * Pick flow: tapping a photo/video opens an in-dialog full-screen preview
 * (this dialog stays composed underneath, grid scroll intact). Back / the
 * back arrow returns to the grid; only "Next" calls [onPick] (parent then
 * opens the StatusEditor). The picker itself never closes on a tap.
 */
@Composable
fun AyxStatusPickerSheet(
    onPick: (Uri, String) -> Unit,
    onDismiss: () -> Unit,
    onSystemPicker: (() -> Unit)? = null,
    onCamera: (() -> Unit)? = null,
    title: String = "Add status",
    showStatusActions: Boolean = true,
    onText: (() -> Unit)? = null,
    onMusic: (() -> Unit)? = null,
    onLayout: (() -> Unit)? = null,
    onVoice: (() -> Unit)? = null,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var catalog by remember { mutableStateOf<MediaCatalog?>(null) }
    var permDenied by remember { mutableStateOf(false) }
    var loadTick by remember { mutableIntStateOf(0) }
    var closing by remember { mutableStateOf(false) }
    // In-dialog preview: previewItem is retained while the exit animation runs,
    // previewOpen drives visibility. Back from preview = grid again, picker stays.
    var previewItem by remember { mutableStateOf<PickerMedia?>(null) }
    var previewIndex by remember { mutableIntStateOf(-1) }
    var previewOpen by remember { mutableStateOf(false) }
    var albumId by remember { mutableStateOf("__all__") }
    var albumMenu by remember { mutableStateOf(false) }
    var sheetFrac by remember { mutableStateOf(0.75f) }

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

    // Fixed sheet height from the screen itself (see doc above): full height
    // below the status bar, identical on every open, window-measure independent.
    val screenHeightDp = LocalConfiguration.current.screenHeightDp.dp
    val density = LocalDensity.current
    val entryFrac = remember { Animatable(1f) }
    val sheetOffsetY = remember { Animatable(0f) }
    var sheetHeightPx by remember(screenHeightDp) {
        mutableIntStateOf(with(density) { screenHeightDp.roundToPx() })
    }

    LaunchedEffect(Unit) {
        // Tween (not spring) + snap: entry always reaches rest, never parks
        // half-open if the animation is interrupted mid-flight.
        entryFrac.animateTo(0f, tween(340, easing = FastOutSlowInEasing))
        entryFrac.snapTo(0f)
    }

    fun slideDownThen(action: () -> Unit, durationMs: Int = 230) {
        if (closing) return
        closing = true
        scope.launch {
            sheetOffsetY.animateTo(0f, tween(35))
            entryFrac.animateTo(1f, tween(durationMs, easing = SheetExitEasing))
            action()
        }
    }

    Dialog(
        onDismissRequest = { if (previewOpen) previewOpen = false else slideDownThen(onDismiss) },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        // Back from preview returns to the grid (picker stays open); back from
        // the grid dismisses the sheet.
        BackHandler { if (previewOpen) previewOpen = false else slideDownThen(onDismiss) }
        val win = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            win?.let { w ->
                w.setGravity(Gravity.BOTTOM)
                w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
                w.setDimAmount(0f)
            }
        }
        // Status-bar inset: sheet top sits just below it. Fallback gap covers
        // dialog windows that report no inset, so the handle never hides
        // under the status icons.
        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        // WhatsApp jaisa: sheet screen ke ~75% se khulti hai (upar status
        // list dikhti rehti hai), handle upar drag karne par full hoti hai.
        // Height screen-config se fixed fraction — kata bug nahi aayega.
        val sheetHeight = (screenHeightDp * sheetFrac).coerceAtLeast(320.dp)
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val ef = entryFrac.value.coerceIn(0f, 1f)
            val scrimAlpha = (1f - ef) * 0.36f
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = scrimAlpha))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        slideDownThen(onDismiss)
                    },
            )
            Surface(
                shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
                color = Color(0xFF14161B),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.08f)),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    // Fixed full height (screen-derived) — NOT maxHeight-based,
                    // so a late/flaky dialog-window measure can never leave
                    // the sheet at a partial, clipped height.
                    .height(sheetHeight)
                    .onSizeChanged { if (it.height > 0) sheetHeightPx = it.height }
                    .graphicsLayer {
                        val sc = 1f - ef * 0.035f
                        scaleX = sc
                        scaleY = sc
                        // Bottom-edge origin: scaling never lifts the sheet's
                        // bottom off the screen edge (no floating gap/kata).
                        transformOrigin = TransformOrigin(0.5f, 1f)
                        translationY = sheetOffsetY.value + ef * sheetHeightPx
                        alpha = 1f - ef * 0.18f
                    }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            ) {
                Box(Modifier.fillMaxSize().navigationBarsPadding()) {
                    Column(Modifier.fillMaxSize()) {
                        // Drag handle (drag down smoothly dismisses)
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .pointerInput(Unit) {
                                    detectVerticalDragGestures(
                                        onVerticalDrag = { _, drag ->
                                            if (drag < 0f && sheetOffsetY.value <= 0f) {
                                                sheetFrac = (sheetFrac - drag / 1400f).coerceIn(0.75f, 0.97f)
                                            } else if (drag > 0f || sheetOffsetY.value > 0f) {
                                                scope.launch {
                                                    sheetOffsetY.snapTo((sheetOffsetY.value + drag).coerceIn(0f, sheetHeightPx.toFloat()))
                                                }
                                            }
                                        },
                                        onDragEnd = {
                                            scope.launch {
                                                if (sheetOffsetY.value > 130f) {
                                                    if (!closing) {
                                                        closing = true
                                                        sheetOffsetY.animateTo(sheetHeightPx.toFloat(), tween(220, easing = SheetExitEasing))
                                                        onDismiss()
                                                    }
                                                } else {
                                                    sheetOffsetY.animateTo(0f, spring(dampingRatio = 0.80f, stiffness = 400f))
                                                }
                                            }
                                        },
                                        onDragCancel = {
                                            scope.launch { sheetOffsetY.animateTo(0f, spring(dampingRatio = 0.80f, stiffness = 400f)) }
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


                        // WhatsApp-style header: X | Add status (center)
                        Box(Modifier.fillMaxWidth().padding(horizontal = 8.dp)) {
                            IconButton(onClick = { slideDownThen(onDismiss) }, modifier = Modifier.align(Alignment.CenterStart)) {
                                AyxIcon(Icons.Filled.Close, "close", tint = Color.White, modifier = Modifier.size(24.dp))
                            }
                            Text(Lang.t(title), color = Color.White, fontSize = 19.sp, fontWeight = FontWeight.Medium,
                                modifier = Modifier.align(Alignment.Center))
                        }
                        if (showStatusActions) {
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                val actions = listOf(
                                    Triple(Icons.Filled.Edit, "Text", onText),
                                    Triple(Icons.Filled.MusicNote, "Music", onMusic),
                                    Triple(Icons.Filled.ViewModule, "Layout", onLayout),
                                    Triple(Icons.Filled.Mic, "Voice", onVoice),
                                )
                                for ((icon, label, act) in actions) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Surface(
                                            onClick = { if (act != null) slideDownThen(act) },
                                            shape = RoundedCornerShape(50),
                                            color = Color(0xFF2A2D33),
                                            modifier = Modifier.size(width = 68.dp, height = 48.dp),
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                AyxIcon(icon, label, tint = Color.White, modifier = Modifier.size(24.dp))
                                            }
                                        }
                                        Spacer(Modifier.height(6.dp))
                                        Text(Lang.t(label), color = Color.White.copy(alpha = 0.85f), fontSize = 13.sp)
                                    }
                                }
                            }
                        }
                        // Recents dropdown (albums)
                        Box(Modifier.fillMaxWidth().padding(start = 18.dp, top = 6.dp, bottom = 8.dp)) {
                            Row(
                                Modifier.clickable(
                                    interactionSource = remember { MutableInteractionSource() }, indication = null,
                                ) { albumMenu = true },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    if (albumId == "__all__") Lang.t("Recents")
                                    else catalog?.albums?.firstOrNull { it.id == albumId }?.name ?: Lang.t("Recents"),
                                    color = Color.White.copy(alpha = 0.85f), fontSize = 16.sp, fontWeight = FontWeight.Medium,
                                )
                                AyxIcon(Icons.Filled.ArrowDropDown, "albums", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(22.dp))
                            }
                            DropdownMenu(expanded = albumMenu, onDismissRequest = { albumMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text(Lang.t("Recents")) },
                                    onClick = { albumId = "__all__"; albumMenu = false },
                                )
                                catalog?.albums?.filter { it.id != "__all__" }?.forEach { alb ->
                                    DropdownMenuItem(
                                        text = { Text("${alb.name} (${alb.count})") },
                                        onClick = { albumId = alb.id; albumMenu = false },
                                    )
                                }
                            }
                        }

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
                                    if (onSystemPicker != null) {
                                        TextButton(onClick = { slideDownThen(onSystemPicker) }) {
                                            Text(Lang.t("Use system gallery instead"), color = Color.White.copy(alpha = 0.7f))
                                        }
                                    }
                                }
                                catalog == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = Color.White)
                                }
                                catalog!!.allItems.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(Lang.t("No photos or videos yet"), color = Color.White.copy(alpha = 0.6f))
                                }
                                else -> {
                                    val shownItems = when (albumId) {
                                        "__all__" -> catalog!!.allItems
                                        "__videos__" -> catalog!!.allItems.filter { it.isVideo }
                                        else -> catalog!!.allItems.filter { it.bucketId == albumId || it.bucketName == albumId }
                                    }
                                    LazyVerticalGrid(
                                    columns = GridCells.Fixed(4),
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(start = 2.dp, end = 2.dp, top = 2.dp, bottom = 24.dp),
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    if (onCamera != null) {
                                        item(key = "__camera__") {
                                            Column(
                                                Modifier.aspectRatio(1f).background(Color(0xFF1E2126))
                                                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { slideDownThen(onCamera) },
                                                horizontalAlignment = Alignment.CenterHorizontally,
                                                verticalArrangement = Arrangement.Center,
                                            ) {
                                                AyxIcon(Icons.Filled.PhotoCamera, "camera", tint = Color(0xFF25D366), modifier = Modifier.size(28.dp))
                                                Spacer(Modifier.height(6.dp))
                                                Text(Lang.t("Camera"), color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp)
                                            }
                                        }
                                    }
                                    itemsIndexed(shownItems, key = { _, it -> it.uri.toString() }) { index, item ->
                                        MediaGridCell(
                                            item = item,
                                            selectedIndex = 0,
                                            singlePickMode = true,
                                            onTap = {
                                                // Preview INSIDE this dialog — the picker
                                                // does not close on pick. Only the
                                                // preview's "Next" calls onPick.
                                                if (!closing) {
                                                    previewItem = item
                                                    previewIndex = index
                                                    previewOpen = true
                                                }
                                            },
                                            onToggleSelect = {},
                                        )
                                    }
                                    }
                                }
                            }
                        }
                    }

                }
            }

            // ---- In-dialog status preview (picker stays open underneath) ----
            // Back / back-arrow / "Gallery" -> grid again. "Next" is the only
            // path that calls onPick and closes the picker (parent then opens
            // the StatusEditor). Swipe left/right moves through the catalog.
            AnimatedVisibility(
                visible = previewOpen,
                enter = fadeIn(tween(170)) + scaleIn(tween(210, easing = FastOutSlowInEasing), initialScale = 0.96f),
                exit = fadeOut(tween(140)) + scaleOut(tween(140), targetScale = 0.97f),
                modifier = Modifier.fillMaxSize(),
            ) {
                val item = previewItem
                if (item != null) {
                    val allItems = when (albumId) { "__all__" -> catalog?.allItems.orEmpty(); "__videos__" -> catalog?.allItems.orEmpty().filter { it.isVideo }; else -> catalog?.allItems.orEmpty().filter { it.bucketId == albumId || it.bucketName == albumId } }
                    var dragX by remember(previewIndex) { mutableStateOf(0f) }
                    Box(
                        Modifier
                            .fillMaxSize()
                            .background(Color.Black)
                            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                            .pointerInput(previewIndex, allItems.size) {
                                detectHorizontalDragGestures(
                                    onHorizontalDrag = { _, drag -> dragX += drag },
                                    onDragEnd = {
                                        val next = when {
                                            dragX < -90f -> previewIndex + 1
                                            dragX > 90f -> previewIndex - 1
                                            else -> previewIndex
                                        }.coerceIn(0, (allItems.size - 1).coerceAtLeast(0))
                                        if (next != previewIndex && next in allItems.indices) {
                                            previewIndex = next
                                            previewItem = allItems[next]
                                        }
                                        dragX = 0f
                                    },
                                    onDragCancel = { dragX = 0f },
                                )
                            },
                    ) {
                        MediaThumbImage(
                            uri = item.uri,
                            px = 1024,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize(),
                        )
                        if (item.isVideo) {
                            Box(
                                Modifier
                                    .align(Alignment.Center)
                                    .size(68.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.55f))
                                    .border(1.5.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                                contentAlignment = Alignment.Center,
                            ) {
                                AyxIcon(Icons.Filled.PlayArrow, "video", tint = Color.White, modifier = Modifier.size(34.dp))
                            }
                        }
                        // Top bar: back to grid + type/duration + counter
                        Row(
                            Modifier
                                .align(Alignment.TopCenter)
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = { previewOpen = false }) {
                                AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "back", tint = Color.White)
                            }
                            Text(
                                if (item.isVideo) "${Lang.t("Video")} • ${fmtDur(item.durationMs)}" else Lang.t("Photo"),
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Spacer(Modifier.weight(1f))
                            if (allItems.size > 1 && previewIndex >= 0) {
                                Text(
                                    "${previewIndex + 1} / ${allItems.size}",
                                    color = Color.White.copy(alpha = 0.75f),
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Medium,
                                    modifier = Modifier.padding(end = 12.dp),
                                )
                            }
                        }
                        // Bottom bar: back to gallery / Next (-> StatusEditor)
                        Row(
                            Modifier
                                .align(Alignment.BottomCenter)
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(horizontal = 18.dp, vertical = 16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                onClick = { previewOpen = false },
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.16f),
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    AyxIcon(Icons.Filled.Collections, "gallery", tint = Color.White, modifier = Modifier.size(18.dp))
                                    Text(Lang.t("Gallery"), color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                                }
                            }
                            Spacer(Modifier.weight(1f))
                            Surface(
                                onClick = {
                                    previewOpen = false
                                    slideDownThen({ onPick(item.uri, if (item.isVideo) "video" else "image") })
                                },
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                shadowElevation = 10.dp,
                            ) {
                                Row(
                                    Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        Lang.t("Next"),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                    )
                                    AyxIcon(Icons.Filled.Send, "next", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(17.dp))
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
    var permDenied by remember { mutableStateOf(false) }
    var loadTick by remember { mutableIntStateOf(0) }
    val selected = remember { mutableStateListOf<Uri>() }

    val entryAnim = remember { Animatable(0f) }
    var rootHeightPx by remember { mutableIntStateOf(1600) }
    LaunchedEffect(Unit) {
        entryAnim.animateTo(1f, spring(dampingRatio = 0.84f, stiffness = 360f))
    }
    fun closeAnimated() {
        scope.launch {
            entryAnim.animateTo(0f, tween(240, easing = SheetExitEasing))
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

    Dialog(
        onDismissRequest = { if (albumMenuOpen) albumMenuOpen = false else closeAnimated() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BackHandler {
            if (albumMenuOpen) albumMenuOpen = false else closeAnimated()
        }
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
                .onSizeChanged { if (it.height > 0) rootHeightPx = it.height }
                .graphicsLayer {
                    val p = entryAnim.value.coerceIn(0f, 1f)
                    alpha = 0.25f + 0.75f * p
                    translationY = (1f - p) * rootHeightPx * 0.65f
                }
                .background(Color(0xFF0E1014))
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Column(Modifier.fillMaxSize()) {
                GalleryHeaderBar(
                    albumTitle = activeAlbum?.name ?: Lang.t("All media"),
                    menuExpanded = albumMenuOpen,
                    hasCatalog = catalog != null,
                    onBack = { if (albumMenuOpen) albumMenuOpen = false else closeAnimated() },
                    onToggleAlbums = { albumMenuOpen = !albumMenuOpen },
                    onToggleSearch = {
                        searchOpen = !searchOpen
                        if (!searchOpen) searchQuery = ""
                        if (searchOpen) albumMenuOpen = true
                    },
                    onCamera = onCamera,
                    onSystemPicker = onSystemPicker,
                )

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
                                            scope.launch {
                                                entryAnim.animateTo(0f, tween(220, easing = SheetExitEasing))
                                                onPickSingle?.invoke(item.uri, if (item.isVideo) "video" else "image")
                                            }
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
                        enter = slideInVertically(spring(0.74f, 440f)) { it } + fadeIn(tween(180)),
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

            AlbumDropdownOverlay(
                visible = albumMenuOpen,
                albums = filteredAlbums,
                activeAlbumId = activeAlbumId,
                searchOpen = searchOpen,
                searchQuery = searchQuery,
                topPadding = 0.dp,
                onSearchChange = { searchQuery = it },
                onSelectAlbum = {
                    activeAlbumId = it
                    albumMenuOpen = false
                },
                onDismiss = { albumMenuOpen = false },
            )
        }
    }
}

/**
 * Unified single-Dialog Chat Attachment Sheet + Full-Screen Album Gallery:
 * - Zero nested-dialog swap or flicker when expanding between sheet and full gallery
 * - Smooth spring height/corner/header morphing (0.60f <-> 1.0f)
 * - Smooth downward slide-out motion graphics on Back, scrim tap, drag down, or send
 * - Floating bottom dock bar morphs cleanly into Send (N) on selection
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
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    var catalog by remember { mutableStateOf<MediaCatalog?>(null) }
    var activeAlbumId by remember { mutableStateOf("__all__") }
    var albumMenuOpen by remember { mutableStateOf(false) }
    var searchOpen by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var permDenied by remember { mutableStateOf(false) }
    var loadTick by remember { mutableIntStateOf(0) }
    var closing by remember { mutableStateOf(false) }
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

    val entryFrac = remember { Animatable(1f) }
    val expandAnim = remember { Animatable(0f) } // 0f = compact sheet, 1f = full gallery
    val sheetOffsetY = remember { Animatable(0f) }
    val swipeX = remember { Animatable(0f) }
    var rootWidthPx by remember { mutableIntStateOf(1080) }
    var sheetHeightPx by remember { mutableIntStateOf(1200) }
    val swipeThresholdPx = with(density) { 105.dp.toPx() }

    LaunchedEffect(Unit) {
        entryFrac.animateTo(0f, spring(dampingRatio = 0.84f, stiffness = 360f))
    }
    fun expandToFull() {
        scope.launch {
            sheetOffsetY.snapTo(0f)
            expandAnim.animateTo(1f, spring(dampingRatio = 0.88f, stiffness = 360f))
        }
    }
    fun collapseToSheet() {
        albumMenuOpen = false
        searchOpen = false
        searchQuery = ""
        scope.launch {
            expandAnim.animateTo(0f, spring(dampingRatio = 0.88f, stiffness = 360f))
        }
    }
    fun slideDownThen(action: () -> Unit, durationMs: Int = 230) {
        if (closing) return
        closing = true
        scope.launch {
            sheetOffsetY.animateTo(0f, tween(35))
            entryFrac.animateTo(1f, tween(durationMs, easing = SheetExitEasing))
            action()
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

    Dialog(
        onDismissRequest = {
            when {
                albumMenuOpen -> albumMenuOpen = false
                expandAnim.value > 0.5f -> collapseToSheet()
                else -> slideDownThen(onDismiss)
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        BackHandler {
            when {
                albumMenuOpen -> albumMenuOpen = false
                expandAnim.value > 0.5f -> collapseToSheet()
                else -> slideDownThen(onDismiss)
            }
        }
        val win = (LocalView.current.parent as? DialogWindowProvider)?.window
        SideEffect {
            win?.let { w ->
                w.setGravity(Gravity.BOTTOM)
                w.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.MATCH_PARENT)
                w.setDimAmount(0f)
            }
        }
        val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
        BoxWithConstraints(
            Modifier
                .fillMaxSize()
                .onSizeChanged { if (it.width > 0) rootWidthPx = it.width },
        ) {
            val p = expandAnim.value.coerceIn(0f, 1f)
            val ef = entryFrac.value.coerceIn(0f, 1f)
            val scrimAlpha = (1f - ef) * (0.36f * (1f - p))
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = scrimAlpha))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        if (p < 0.5f) slideDownThen(onDismiss)
                    },
            )
            val containerH = maxHeight * (0.60f + 0.40f * p)
            val topRadius = (28f * (1f - p)).dp
            val bgCol = lerp(Color(0xFF14161B), Color(0xFF0E1014), p)
            val swipeFrac = (swipeX.value / rootWidthPx.coerceAtLeast(1)).coerceIn(0f, 1f)

            Surface(
                shape = RoundedCornerShape(topStart = topRadius, topEnd = topRadius),
                color = bgCol,
                border = if (p < 0.96f) BorderStroke(1.dp, Color.White.copy(alpha = 0.08f * (1f - p))) else null,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(containerH)
                    .onSizeChanged { if (it.height > 0) sheetHeightPx = it.height }
                    .pointerInput(albumMenuOpen) {
                        detectHorizontalDragGestures(
                            onHorizontalDrag = { _, drag ->
                                if (expandAnim.value > 0.35f && (drag > 0f || swipeX.value > 0f)) {
                                    scope.launch { swipeX.snapTo((swipeX.value + drag).coerceIn(0f, rootWidthPx.toFloat())) }
                                }
                            },
                            onDragEnd = {
                                if (expandAnim.value <= 0.35f) return@detectHorizontalDragGestures
                                scope.launch {
                                    if (swipeX.value > swipeThresholdPx) {
                                        if (albumMenuOpen) {
                                            albumMenuOpen = false
                                            swipeX.animateTo(0f, spring(dampingRatio = 0.85f, stiffness = 420f))
                                        } else {
                                            swipeX.animateTo(0f, spring(dampingRatio = 0.88f, stiffness = 360f))
                                            collapseToSheet()
                                        }
                                    } else {
                                        swipeX.animateTo(0f, spring(dampingRatio = 0.84f, stiffness = 440f))
                                    }
                                }
                            },
                            onDragCancel = {
                                scope.launch { swipeX.animateTo(0f, spring(dampingRatio = 0.84f, stiffness = 440f)) }
                            },
                        )
                    }
                    .graphicsLayer {
                        val sc = 1f - ef * 0.035f
                        scaleX = sc
                        scaleY = sc
                        translationX = swipeX.value
                        translationY = sheetOffsetY.value + ef * sheetHeightPx
                        alpha = (1f - swipeFrac * 0.35f) * (1f - ef * 0.18f)
                    }
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
            ) {
                Box(Modifier.fillMaxSize().navigationBarsPadding()) {
                    Column(Modifier.fillMaxSize()) {
                        if (p > 0.01f) {
                            Spacer(Modifier.height(statusTop * p))
                        }

                        if (p < 0.72f) {
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height(((1f - p) * 22f).coerceAtLeast(0f).dp)
                                    .graphicsLayer { alpha = (1f - p * 1.45f).coerceIn(0f, 1f) }
                                    .pointerInput(Unit) {
                                        detectVerticalDragGestures(
                                            onVerticalDrag = { _, drag ->
                                                scope.launch {
                                                    sheetOffsetY.snapTo((sheetOffsetY.value + drag).coerceIn(-160f, sheetHeightPx.toFloat()))
                                                }
                                            },
                                            onDragEnd = {
                                                scope.launch {
                                                    when {
                                                        sheetOffsetY.value < -70f -> expandToFull()
                                                        sheetOffsetY.value > 130f -> {
                                                            if (!closing) {
                                                                closing = true
                                                                sheetOffsetY.animateTo(sheetHeightPx.toFloat(), tween(220, easing = SheetExitEasing))
                                                                onDismiss()
                                                            }
                                                        }
                                                        else -> sheetOffsetY.animateTo(0f, spring(dampingRatio = 0.80f, stiffness = 400f))
                                                    }
                                                }
                                            },
                                            onDragCancel = {
                                                scope.launch { sheetOffsetY.animateTo(0f, spring(dampingRatio = 0.80f, stiffness = 400f)) }
                                            },
                                        )
                                    },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(
                                    Modifier
                                        .size(width = 38.dp, height = 4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(Color.White.copy(alpha = 0.35f)),
                                )
                            }
                        }

                        if (p > 0.06f) {
                            val hdrAlpha = ((p - 0.14f) / 0.86f).coerceIn(0f, 1f)
                            Box(
                                Modifier
                                    .fillMaxWidth()
                                    .height((58f * p).dp)
                                    .graphicsLayer { alpha = hdrAlpha },
                            ) {
                                GalleryHeaderBar(
                                    albumTitle = activeAlbum?.name ?: Lang.t("All media"),
                                    menuExpanded = albumMenuOpen,
                                    hasCatalog = catalog != null,
                                    onBack = { if (albumMenuOpen) albumMenuOpen = false else collapseToSheet() },
                                    onToggleAlbums = { albumMenuOpen = !albumMenuOpen },
                                    onToggleSearch = {
                                        searchOpen = !searchOpen
                                        if (!searchOpen) searchQuery = ""
                                        if (searchOpen) albumMenuOpen = true
                                    },
                                    onCamera = { slideDownThen(onCamera) },
                                    onSystemPicker = { slideDownThen(onFallbackSystemGallery) },
                                )
                            }
                        }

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
                                    TextButton(onClick = { slideDownThen(onFallbackSystemGallery) }) {
                                        Text(Lang.t("Use system gallery instead"), color = Color.White.copy(alpha = 0.7f))
                                    }
                                }
                                catalog == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = Color.White)
                                }
                                visibleItems.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text(Lang.t("No photos or videos yet"), color = Color.White.copy(alpha = 0.6f))
                                }
                                else -> LazyVerticalGrid(
                                    columns = GridCells.Fixed(3),
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(
                                        start = (6f - 4f * p).dp,
                                        end = (6f - 4f * p).dp,
                                        top = 2.dp,
                                        bottom = 90.dp,
                                    ),
                                    horizontalArrangement = Arrangement.spacedBy((4f - 2f * p).dp),
                                    verticalArrangement = Arrangement.spacedBy((4f - 2f * p).dp),
                                ) {
                                    items(visibleItems, key = { it.uri.toString() }) { item ->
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

                    val showDock = selected.isNotEmpty() || p < 0.85f
                    if (showDock) {
                        val dockAlpha = if (selected.isNotEmpty()) 1f else (1f - p * 1.15f).coerceIn(0f, 1f)
                        Box(
                            Modifier
                                .align(if (p > 0.55f && selected.isNotEmpty()) Alignment.BottomEnd else Alignment.BottomCenter)
                                .padding(horizontal = 18.dp, vertical = 14.dp)
                                .graphicsLayer { alpha = dockAlpha },
                        ) {
                            AnimatedContent(
                                targetState = selected.isNotEmpty(),
                                transitionSpec = {
                                    (fadeIn(tween(180)) + scaleIn(spring(0.75f, 440f), initialScale = 0.90f)) togetherWith
                                        (fadeOut(tween(120)) + scaleOut(tween(120), targetScale = 0.92f))
                                },
                                label = "attachDock",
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
                                                    slideDownThen({ onPickMediaBatch(batch) })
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
                                                        "${Lang.t("Add")} (${selected.size})",
                                                        color = MaterialTheme.colorScheme.onPrimary,
                                                        fontWeight = FontWeight.Bold,
                                                    )
                                                    AyxIcon(Icons.Filled.Check, "add", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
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
                                            IconButton(onClick = { slideDownThen(onCamera) }, modifier = Modifier.size(42.dp)) {
                                                AyxIcon(Icons.Filled.PhotoCamera, "camera", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(21.dp))
                                            }
                                            IconButton(onClick = { slideDownThen(onAttachFiles) }, modifier = Modifier.size(42.dp)) {
                                                AyxIcon(Icons.Filled.AttachFile, "files", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(21.dp))
                                            }
                                            Surface(
                                                onClick = { expandToFull() },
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
                                            IconButton(onClick = { slideDownThen(onOpenScheduled) }, modifier = Modifier.size(42.dp)) {
                                                AyxIcon(Icons.Filled.Schedule, "schedule", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(21.dp))
                                            }
                                            IconButton(onClick = { expandToFull() }, modifier = Modifier.size(42.dp)) {
                                                AyxIcon(Icons.Filled.ExpandLess, "expand", tint = Color.White.copy(alpha = 0.85f), modifier = Modifier.size(22.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    AlbumDropdownOverlay(
                        visible = albumMenuOpen && p > 0.45f,
                        albums = filteredAlbums,
                        activeAlbumId = activeAlbumId,
                        searchOpen = searchOpen,
                        searchQuery = searchQuery,
                        topPadding = statusTop * p,
                        onSearchChange = { searchQuery = it },
                        onSelectAlbum = {
                            activeAlbumId = it
                            albumMenuOpen = false
                        },
                        onDismiss = { albumMenuOpen = false },
                    )
                }
            }
        }
    }
}
