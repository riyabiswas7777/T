package ayx.whatsapp

import ayx.whatsapp.ui.ayxDialogAlpha
import ayx.whatsapp.ui.safeBlur
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.zIndex
import android.net.Uri
import android.provider.Settings
import android.media.MediaMetadataRetriever
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.key
import androidx.compose.ui.unit.sp
import androidx.compose.ui.graphics.drawscope.translate
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.first
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.ButtonDefaults
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext


/** Shared async loader returning (songArtBitmap, mediaBackdropBitmap) off the UI thread. */
@Composable
internal fun rememberMusicOrMediaBackdrops(
    songImage: String?,
    songTitle: String,
    songArtist: String,
    backdropUri: Uri?,
    backdropType: String,
    backdropBytes: ByteArray?,
): Pair<ImageBitmap?, ImageBitmap?> {
    val ctx = LocalContext.current
    val songArtBmp by produceState<ImageBitmap?>(null, songImage, songTitle, songArtist) {
        value = withContext(Dispatchers.IO) {
            val artUrl = songImage?.takeIf { it.isNotBlank() }
                ?: if (songTitle.isNotBlank()) runCatching { MusicProviders.resolveCoverArt(songTitle, songArtist) }.getOrNull() else null
            if (!artUrl.isNullOrBlank()) {
                runCatching {
                    val conn = (java.net.URL(artUrl).openConnection() as java.net.HttpURLConnection).apply {
                        connectTimeout = 5000
                        readTimeout = 8000
                        setRequestProperty("User-Agent", "Mozilla/5.0")
                    }
                    try {
                        if (conn.responseCode in 200..299) {
                            val bytes = conn.inputStream.use { it.readBytes() }
                            MediaTools.decodeDisplayBitmap(bytes, 1080)?.asImageBitmap()
                        } else null
                    } finally {
                        conn.disconnect()
                    }
                }.getOrNull()
            } else null
        }
    }
    val statusMediaBmp by produceState<ImageBitmap?>(null, backdropUri, backdropType, backdropBytes) {
        value = withContext(Dispatchers.IO) {
            when {
                backdropBytes != null -> MediaTools.decodeDisplayBitmap(backdropBytes, 1080)?.asImageBitmap()
                backdropUri != null && backdropType == "video" -> {
                    val mmr = MediaMetadataRetriever()
                    try {
                        mmr.setDataSource(ctx, backdropUri)
                        mmr.getFrameAtTime(0)?.asImageBitmap()
                    } catch (_: Exception) {
                        null
                    } finally {
                        runCatching { mmr.release() }
                    }
                }
                backdropUri != null -> MediaTools.decodeDisplayBitmap(ctx, backdropUri, 1080)?.asImageBitmap()
                else -> null
            }
        }
    }
    return songArtBmp to statusMediaBmp
}


@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LyricsStyleLivePreview(
    sampleLine: String,
    activeStyle: Int,
    pickedColor: Int,
    accentCol: Color,
) {
    var previewPosMs by remember(activeStyle, pickedColor) { mutableStateOf(0L) }
    LaunchedEffect(activeStyle, pickedColor) {
        previewPosMs = 0L
        while (true) {
            for (step in 0..26) {
                previewPosMs = step * 80L
                delay(80L)
            }
            delay(500L)
            previewPosMs = 0L
        }
    }
    val isDarkSwatch = pickedColor == 0xFF000000.toInt()
    val previewStageBg = if (isDarkSwatch) {
        Brush.linearGradient(listOf(Color(0xFFDFDFEA), Color(0xFFC2C6D4)))
    } else {
        Brush.radialGradient(
            listOf(accentCol.copy(alpha = 0.24f), Color(0xFF141822)),
        )
    }
    Box(
        Modifier.fillMaxWidth()
            .height(74.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(previewStageBg)
            .border(1.dp, Color.White.copy(alpha = 0.12f), RoundedCornerShape(20.dp))
            .padding(horizontal = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (activeStyle == LyricsStyleStore.REVEAL) {
            val words = remember(sampleLine) { sampleLine.trim().uppercase().split(Regex("\\s+")).filter { it.isNotEmpty() }.ifEmpty { listOf("DIL", "BAN", "GIAA") } }
            val ph = (previewPosMs / 1700f).coerceIn(0f, 1f)
            val shown = kotlin.math.ceil(ph * words.size).toInt().coerceIn(1, words.size)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                verticalArrangement = Arrangement.Center,
            ) {
                for (i in 0 until shown) {
                    Text(
                        words[i],
                        color = if (i == shown - 1) accentCol else if (isDarkSwatch) Color(0xFF181A20) else Color.White,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Black,
                    )
                }
            }
        } else {
            key(activeStyle, previewPosMs < 80L) {
                StyledLyricLine(
                    text = sampleLine,
                    lineStart = 0L,
                    posMs = previewPosMs,
                    style = activeStyle,
                    scale = 0.68f,
                    modifier = Modifier.fillMaxWidth(),
                    lineEndMs = 2000L,
                )
            }
        }
    }
}


@Composable
internal fun LyricsStyleChooserDialog(
    sampleLine: String,
    onDismiss: () -> Unit,
) {
    val activeStyle by LyricsStyleStore.style
    val pickedColor by LyricsStyleStore.colorArgb
    val accentArgb = LyricsStyleStore.activeColorArgb()
    val accentCol = Color(accentArgb)
    val maxH = (LocalConfiguration.current.screenHeightDp * 0.80f).dp
    val cfg = LocalView.current
    DisposableEffect(cfg) {
        (cfg.parent as? DialogWindowProvider)?.window?.setDimAmount(0.45f)
        onDispose {}
    }
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Box(
            Modifier.fillMaxSize()
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onDismiss)
                .padding(horizontal = 14.dp, vertical = 20.dp),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .heightIn(max = maxH)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
                shape = RoundedCornerShape(28.dp),
                color = Color(0xFF0E1117).copy(alpha = 0.94f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                shadowElevation = 0.dp,
            ) {
                Column(Modifier.padding(18.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            Modifier.size(38.dp).clip(CircleShape)
                                .background(AYX_GREEN.copy(alpha = 0.16f))
                                .border(1.dp, AYX_GREEN.copy(alpha = 0.45f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            AyxIcon(Icons.Filled.AutoAwesome, null, tint = AYX_GREEN, modifier = Modifier.size(19.dp))
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(Lang.t("Lyrics style"), color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text(
                                Lang.f("%s · %s", LyricsStyleStore.label(activeStyle), LyricsStyleStore.colorLabel(pickedColor)),
                                color = Color.White.copy(alpha = 0.65f),
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        AyxDarkGlassCircle(onClick = onDismiss, size = 34.dp) {
                            AyxIcon(Icons.Filled.Close, "Close", tint = Color.White, modifier = Modifier.size(17.dp))
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    // Isolated leaf composable: animation ticks never recompose the 54 preset rows below.
                    LyricsStyleLivePreview(sampleLine = sampleLine, activeStyle = activeStyle, pickedColor = pickedColor, accentCol = accentCol)

                    Spacer(Modifier.height(14.dp))

                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(Lang.t("Highlight color"), color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text(LyricsStyleStore.colorLabel(pickedColor), color = Color.White.copy(alpha = 0.62f), style = MaterialTheme.typography.labelSmall)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        LyricsStyleStore.COLOR_OPTIONS.forEach { opt ->
                            val isSel = pickedColor == opt.argb
                            val swCol = if (opt.argb == 0) Color(0xFFFF4848) else Color(opt.argb)
                            val bright = (0.299f * swCol.red + 0.587f * swCol.green + 0.114f * swCol.blue) > 0.62f
                            val scale by animateFloatAsState(if (isSel) 1.12f else 1f, spring(stiffness = Spring.StiffnessMedium), label = "swScale")
                            Box(
                                Modifier
                                    .size(38.dp)
                                    .graphicsLayer { scaleX = scale; scaleY = scale }
                                    .clip(CircleShape)
                                    .background(swCol)
                                    .border(
                                        width = if (isSel) 2.5.dp else 1.2.dp,
                                        color = if (isSel) Color.White else Color.White.copy(alpha = 0.42f),
                                        shape = CircleShape,
                                    )
                                    .clickable { LyricsStyleStore.setColor(opt.argb) },
                                contentAlignment = Alignment.Center,
                            ) {
                                if (isSel) {
                                    AyxIcon(Icons.Filled.Check, opt.label, tint = if (bright) Color.Black else Color.White, modifier = Modifier.size(18.dp))
                                } else if (opt.argb == 0) {
                                    Text(Lang.t("A"), color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    var selectedCat by remember { mutableStateOf("All") }
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(Lang.t("Alight Motion & Kinetic Styles"), color = Color.White, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                        Text("${LyricsStyleStore.OPTIONS.size} presets", color = AYX_GREEN, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(8.dp))
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        LyricsStyleStore.CATEGORIES.forEach { cat ->
                            val activeCat = selectedCat == cat
                            Box(
                                Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(if (activeCat) AYX_GREEN.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.07f))
                                    .border(1.dp, if (activeCat) AYX_GREEN.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.12f), RoundedCornerShape(14.dp))
                                    .clickable { selectedCat = cat }
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                            ) {
                                Text(cat, color = if (activeCat) AYX_GREEN else Color.White.copy(alpha = 0.76f), fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))

                    val filteredPairs = remember(selectedCat) {
                        val list = if (selectedCat == "All") LyricsStyleStore.OPTIONS
                        else LyricsStyleStore.OPTIONS.filter { it.category == selectedCat }
                        list.chunked(2)
                    }

                    LazyColumn(
                        Modifier.weight(1f, fill = false),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(filteredPairs, key = { p -> p.first().id }) { pair ->
                            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                pair.forEach { opt ->
                                    val sel = activeStyle == opt.id
                                    Surface(
                                        modifier = Modifier.weight(1f)
                                            .clip(RoundedCornerShape(18.dp))
                                            .clickable { LyricsStyleStore.setStyle(opt.id) },
                                        shape = RoundedCornerShape(18.dp),
                                        color = if (sel) AYX_GREEN.copy(alpha = 0.18f) else Color.White.copy(alpha = 0.06f),
                                        border = BorderStroke(
                                            if (sel) 1.5.dp else 1.dp,
                                            if (sel) AYX_GREEN.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.10f),
                                        ),
                                    ) {
                                        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                                            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    opt.label,
                                                    color = if (sel) Color.White else Color.White.copy(alpha = 0.92f),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = if (sel) FontWeight.Bold else FontWeight.SemiBold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f),
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Box(
                                                    Modifier
                                                        .clip(RoundedCornerShape(8.dp))
                                                        .background(if (sel) AYX_GREEN.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.10f))
                                                        .padding(horizontal = 5.dp, vertical = 1.dp),
                                                ) {
                                                    Text(opt.badge, color = if (sel) AYX_GREEN else Color.White.copy(alpha = 0.72f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
                                                }
                                                if (sel) {
                                                    Spacer(Modifier.width(4.dp))
                                                    Box(
                                                        Modifier.size(18.dp).clip(CircleShape).background(AYX_GREEN),
                                                        contentAlignment = Alignment.Center,
                                                    ) {
                                                        AyxIcon(Icons.Filled.Check, null, tint = Color.Black, modifier = Modifier.size(12.dp))
                                                    }
                                                }
                                            }
                                            Spacer(Modifier.height(3.dp))
                                            Text(
                                                opt.desc,
                                                color = Color.White.copy(alpha = 0.62f),
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 2,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
                                    }
                                }
                                if (pair.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }

                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth().height(46.dp),
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AYX_GREEN, contentColor = Color.Black),
                    ) {
                        Text(Lang.t("Done"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}


/**
 * AI Lyrics Translate — REAL backend ([GatewayClient.translateLinesEx] → Node /translatelines).
 * Shows soft-blurred artwork / status media behind a frosted glass center stage so lyrics stay
 * crisp, centered and readable in Hindi / English / other languages.
 */
@Composable
internal fun AiLyricsTranslateSheet(
    songTitle: String,
    lyrics: List<Pair<Long, String>>,
    songArtist: String = "",
    songImage: String? = null,
    backdropUri: Uri? = null,
    backdropType: String = "",
    backdropBytes: ByteArray? = null,
    onApply: (List<Pair<Long, String>>) -> Unit,
    onCancel: () -> Unit,
    onOpenApiSettings: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val hasLyrics = lyrics.isNotEmpty()
    var lang by remember { mutableStateOf("English") }
    var langOpen by remember { mutableStateOf(false) }
    var manual by remember { mutableStateOf("") }
    var translating by remember { mutableStateOf(false) }
    var translated by remember { mutableStateOf<List<String>?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var needKey by remember { mutableStateOf(false) }
    val (songArtBmp, statusMediaBmp) = rememberMusicOrMediaBackdrops(
        songImage = songImage,
        songTitle = songTitle,
        songArtist = songArtist,
        backdropUri = backdropUri,
        backdropType = backdropType,
        backdropBytes = backdropBytes,
    )
    val bgBitmap = statusMediaBmp ?: songArtBmp
    // Original lyrics are ALWAYS shown romanized (Roman letters), like everywhere else in the app.
    var romanOrig by remember(lyrics) { mutableStateOf<List<String>?>(null) }
    LaunchedEffect(lyrics) {
        romanOrig = null
        if (lyrics.any { hasNativeScript(it.second) }) {
            romanOrig = romanizeLyricPairs(lyrics).map { it.second }
        }
    }
    val shownOrig = romanOrig ?: lyrics.map { it.second }
    val srcLines = if (hasLyrics) shownOrig else manual.lines().map { it.trim() }.filter { it.isNotEmpty() }
    fun runTranslate() {
        error = null; needKey = false
        if (srcLines.isEmpty()) { error = if (hasLyrics) Lang.t(Lang.t("No lyrics to translate.")) else Lang.t(Lang.t("Type or paste the lyrics first, one line per row.")); return }
        translating = true; translated = null
        scope.launch {
            val (out, err) = GatewayClient.translateLinesEx(srcLines, romanize = false, lang = lang)
            translating = false
            when {
                err != null && err.contains("no AI key", ignoreCase = true) -> needKey = true
                err != null -> error = err
                out.size != srcLines.size || out.zip(srcLines).all { (a, b) -> a == b } ->
                    error = Lang.t("Translation unavailable — the backend returned no usable translation.")
                else -> translated = romanizeStrings(out)
            }
        }
    }
    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        val lyricsModalBackdrop = rememberAyxChromeBackdropState()
        Box(Modifier.fillMaxSize().background(Color(0xFF090B0F))) {
            Box(
                Modifier.fillMaxSize().ayxEdgeBlurs(
                    topStripHeight = 0.dp,
                    topEnabled = false,
                    topMaxRadius = 0.dp,
                    backdropState = lyricsModalBackdrop,
                    backdropCaptureEnabled = AyxNaviSettings.liquidGlass.value,
                    backdropBackground = Color(0xFF090B0F),
                ),
            ) {
                if (bgBitmap != null) {
                    Image(
                        bitmap = bgBitmap,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = 0.56f,
                        modifier = Modifier.fillMaxSize().safeBlur(18.dp),
                    )
                }
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(
                            listOf(
                                Color(0xFF0A0E14).copy(alpha = 0.62f),
                                Color(0xFF080B10).copy(alpha = if (bgBitmap != null) 0.44f else 0.78f),
                                Color(0xFF07090D).copy(alpha = 0.92f),
                            )
                        )
                    )
                )
            }
            Column(
                Modifier.fillMaxSize()
                    .statusBarsPadding()
                    .displayCutoutPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                CompositionLocalProvider(LocalAyxChromeBackdrop provides lyricsModalBackdrop) {
                    AyxDarkModalHeader(
                        title = Lang.t("AI Lyrics Translate"),
                        subtitle = songTitle,
                        onLeading = onCancel,
                        leadingIcon = { AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "Cancel", tint = Color.White) },
                    )
                }
                Spacer(Modifier.height(12.dp))
                val tr = translated
                if (hasLyrics) {
                    // Centered frosted-glass original lyrics card
                    Surface(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        shape = RoundedCornerShape(24.dp),
                        color = Color(0xFF0D1118).copy(alpha = 0.58f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                    ) {
                        Column(
                            Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.White.copy(alpha = 0.10f),
                            ) {
                                Text(
                                    Lang.t("ORIGINAL LYRICS"),
                                    color = Color.White.copy(alpha = 0.78f),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Column(
                                Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                shownOrig.forEach { line ->
                                    Text(
                                        line,
                                        color = Color.White.copy(alpha = 0.92f),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    Surface(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        shape = RoundedCornerShape(24.dp),
                        color = Color(0xFF0D1118).copy(alpha = 0.58f),
                        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
                    ) {
                        Column(
                            Modifier.fillMaxSize().padding(16.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(Lang.t("No synced lyrics found"), color = Color(0xFFFFB84D), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(4.dp))
                            Text(
                                Lang.t("Paste or type lyrics below to translate accurately."),
                                color = Color.White.copy(alpha = 0.65f),
                                style = MaterialTheme.typography.labelSmall,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedTextField(
                                value = manual,
                                onValueChange = { manual = it; translated = null },
                                placeholder = { Text(Lang.t("Type or paste lyrics…"), color = Color.White.copy(alpha = 0.45f)) },
                                minLines = 5,
                                maxLines = 12,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(textAlign = TextAlign.Center),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedTextColor = Color.White,
                                    unfocusedTextColor = Color.White,
                                    cursorColor = Color.White,
                                    focusedBorderColor = Color.White.copy(alpha = 0.4f),
                                    unfocusedBorderColor = Color.White.copy(alpha = 0.2f),
                                ),
                                modifier = Modifier.fillMaxWidth().weight(1f),
                            )
                        }
                    }
                }
                if (tr != null) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        shape = RoundedCornerShape(24.dp),
                        color = Color(0xFF0B1C16).copy(alpha = 0.66f),
                        border = BorderStroke(1.dp, Color(0xFF7ED957).copy(alpha = 0.45f)),
                    ) {
                        Column(
                            Modifier.fillMaxSize().padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF7ED957).copy(alpha = 0.18f),
                            ) {
                                Text(
                                    Lang.f("TRANSLATED · %s", lang.uppercase()),
                                    color = Color(0xFF7ED957),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Column(
                                Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                tr.forEach { line ->
                                    Text(
                                        line,
                                        color = Color.White,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        textAlign = TextAlign.Center,
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    listOf("Hindi", "English").forEach { l ->
                        val sel = lang == l
                        Surface(
                            shape = CircleShape,
                            color = if (sel) Color.White.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
                            border = BorderStroke(1.dp, if (sel) Color.White.copy(alpha = 0.85f) else Color.White.copy(alpha = 0.22f)),
                            modifier = Modifier.clip(CircleShape).clickable { lang = l; translated = null },
                        ) {
                            Text(
                                l,
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (sel) FontWeight.Bold else FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                            )
                        }
                    }
                    Box {
                        Surface(
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.10f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
                            modifier = Modifier.clip(CircleShape).clickable { langOpen = !langOpen },
                        ) {
                            Text(
                                Lang.f("🌐 %s ▾", lang),
                                color = Color.White,
                                style = MaterialTheme.typography.labelLarge,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            )
                        }
                        DropdownMenu(expanded = langOpen, onDismissRequest = { langOpen = false }, shape = RoundedCornerShape(22.dp), containerColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.94f), tonalElevation = 0.dp, shadowElevation = 0.dp, border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f))) {
                            TRANSLATE_LANGS.forEach { l ->
                                DropdownMenuItem(
                                    text = { Text(l, fontWeight = if (l == lang) FontWeight.Bold else FontWeight.Normal) },
                                    onClick = { lang = l; langOpen = false; translated = null },
                                )
                            }
                        }
                    }
                }
                if (needKey) {
                    Spacer(Modifier.height(8.dp))
                    Text(Lang.t("Add a provider in Settings → AI Assistant → API configuration."), color = Color(0xFFFFB84D), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                    TextButton(onClick = onOpenApiSettings) { Text(Lang.t("Open API settings"), color = Color.White) }
                }
                if (error != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(error!!, color = Color(0xFFFF8A80), style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
                    TextButton(onClick = { runTranslate() }, enabled = !translating) { Text(Lang.t("Retry"), color = Color.White) }
                }
                Spacer(Modifier.height(10.dp))
                if (tr != null) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        OutlinedButton(
                            onClick = { translated = null },
                            shape = RoundedCornerShape(24.dp),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                            modifier = Modifier.weight(0.9f).height(48.dp),
                        ) { Text(Lang.t("Discard"), color = Color.White) }
                        Button(
                            onClick = {
                                val applied = if (hasLyrics) lyrics.mapIndexed { i, pr -> pr.first to tr[i] }
                                else tr.mapIndexed { i, s -> (i * 4000L) to s }
                                onApply(applied)
                            },
                            shape = RoundedCornerShape(24.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AYX_GREEN, contentColor = Color.Black),
                            modifier = Modifier.weight(1.4f).height(48.dp),
                        ) { Text(Lang.t("Apply translation"), fontWeight = FontWeight.Bold) }
                    }
                } else {
                    Button(
                        onClick = { runTranslate() },
                        enabled = !translating,
                        shape = RoundedCornerShape(24.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = Color.Black),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        if (translating) {
                            CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.Black)
                            Spacer(Modifier.size(8.dp))
                            Text(Lang.t("Translating…"), fontWeight = FontWeight.Bold)
                        } else {
                            Text(Lang.f("Translate to %s", lang), fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}


/** In-context API-key entry for translation (Groq-compatible). Saves via [GatewayClient.patchSettings]; the full page lives in Settings → AI Assistant. */
@Composable
internal fun LyricsApiDialog(onClose: () -> Unit) {
    val scope = rememberCoroutineScope()
    var settings by remember { mutableStateOf<GatewayClient.Settings?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(Unit) { runCatching { GatewayClient.getSettings() }.onSuccess { settings = it }.onFailure { error = it.message } }
    Dialog(onDismissRequest = onClose, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        StyledSurface(
            shape = uiShapeFor(28),
            color = dialogBg().copy(alpha = ayxDialogAlpha()),
            modifier = Modifier.fillMaxWidth(0.94f).widthIn(max = 560.dp).fillMaxHeight(0.88f),
        ) {
            Column(Modifier.fillMaxSize().padding(horizontal = 20.dp)) {
                Spacer(Modifier.height(20.dp))
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(Lang.t("API configuration"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Spacer(Modifier.height(2.dp))
                        Text(
                            Lang.t("Provider for lyrics translation, replies and voice"),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onClose) { AyxIcon(Icons.Filled.Close, "close") }
                }
                Spacer(Modifier.height(16.dp))
                Column(
                    Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    val current = settings
                    when {
                        current != null -> AiApiSettings(current, onSaved = { settings = it }) { patch ->
                            scope.launch { runCatching { GatewayClient.patchSettings(patch) }.onSuccess { settings = it }.onFailure { error = it.message } }
                        }
                        error == null -> Row(
                            Modifier.fillMaxWidth().padding(vertical = 36.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.5.dp)
                            Spacer(Modifier.width(12.dp))
                            Text(Lang.t("Loading…"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    error?.let {
                        Text(Lang.t(it), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                    Spacer(Modifier.height(4.dp))
                }
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onClose,
                    shape = uiShapeFor(16),
                    modifier = Modifier.fillMaxWidth().height(54.dp),
                ) { Text(Lang.t("Done"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold) }
                Spacer(Modifier.height(20.dp))
            }
        }
    }
}


/** Manual lyrics entry (used when the provider has no lyrics for a song). */
@Composable
internal fun ManualLyricsDialog(onDone: (List<String>) -> Unit, onCancel: () -> Unit) {
    var text by remember { mutableStateOf("") }
    Dialog(onDismissRequest = onCancel) {
        Surface(shape = uiShapeFor(18), color = Color(0xFF161616)) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(Lang.t("Enter lyrics manually"), color = Color.White, style = MaterialTheme.typography.titleMedium)
                Text(Lang.t("One line per row — they will be used for this status exactly as typed."),
                    color = Color.White.copy(alpha = 0.6f), style = MaterialTheme.typography.bodySmall)
                OutlinedTextField(text, { text = it }, placeholder = { Text(Lang.t("Type or paste lyrics…"), color = Color.White.copy(alpha = 0.45f)) },
                    minLines = 6, maxLines = 12,
                    colors = OutlinedTextFieldDefaults.colors(focusedTextColor = Color.White, unfocusedTextColor = Color.White, cursorColor = Color.White,
                        focusedBorderColor = Color.White.copy(alpha = 0.4f), unfocusedBorderColor = Color.White.copy(alpha = 0.2f)),
                    modifier = Modifier.fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onCancel) { Text(Lang.t("Cancel"), color = Color.White.copy(alpha = 0.7f)) }
                    Spacer(Modifier.size(8.dp))
                    Button(onClick = {
                        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
                        if (lines.isNotEmpty()) onDone(lines)
                    }, enabled = text.isNotBlank()) { Text(Lang.t("Use these lyrics")) }
                }
            }
        }
    }
}


@Composable
private fun FullScreenContactPicker(
    title: String,
    subtitle: String,
    infoBanner: String? = null,
    contacts: List<DeviceContact>,
    dpCache: MutableMap<String, ImageBitmap?>,
    initialSelected: Set<String>,
    accentColor: Color,
    onBack: () -> Unit,
    onDone: (Set<String>) -> Unit,
) {
    var sel by remember { mutableStateOf(initialSelected) }
    var searchOpen by remember { mutableStateOf(false) }
    var q by remember { mutableStateOf("") }

    // Recent chats (people you talked with) FIRST, then remaining saved contacts
    val allEntries = remember(contacts, StatusDraftExtras.recentChats) {
        val seen = HashSet<String>()
        val list = ArrayList<Triple<String, String, Boolean>>() // jid, name, isRecent
        val recentByDigits = HashMap<String, String>()
        for ((rj, rname) in StatusDraftExtras.recentChats) {
            val dig = rj.substringBefore("@")
            if (dig.length >= 7) {
                recentByDigits[dig] = rj
                if (dig.length > 10) recentByDigits[dig.takeLast(10)] = rj
            }
            if (seen.add(rj)) list.add(Triple(rj, rname, true))
        }
        for (c in contacts) {
            val rawD = c.number.filter { it.isDigit() }.trimStart('0')
            if (rawD.length < 7) continue
            val matched = recentByDigits[rawD] ?: recentByDigits[rawD.takeLast(10)]
            val jid = matched ?: (if (rawD.length == 10) "91$rawD@s.whatsapp.net" else "$rawD@s.whatsapp.net")
            if (seen.add(jid)) list.add(Triple(jid, c.name, false))
        }
        list
    }
    val filtered = remember(allEntries, q) {
        if (q.isBlank()) allEntries else allEntries.filter {
            it.second.contains(q, true) || it.first.substringBefore("@").contains(q)
        }
    }
    val recentFiltered = remember(filtered) { filtered.filter { it.third } }
    val otherFiltered = remember(filtered) { filtered.filter { !it.third } }

    Box(
        Modifier.fillMaxSize().zIndex(120f).background(MaterialTheme.colorScheme.background)
            .navigationBarsPadding()
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        ContactPickerLayout(
            title = title, subtitle = if (sel.isEmpty()) subtitle else Lang.f("%s selected", sel.size), onBack = onBack,
            searchOpen = searchOpen, query = q, searchHint = Lang.t("Search chats & contacts"),
            onSearch = { searchOpen = !searchOpen; if (!searchOpen) q = "" },
            onQuery = { q = it },
            onSelectAll = {
                val visible = filtered.map { it.first }.toSet()
                sel = if (visible.isNotEmpty() && sel.containsAll(visible)) sel - visible else sel + visible
            },
        ) {
            if (infoBanner != null) item {
                Text(infoBanner, style = MaterialTheme.typography.bodySmall,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))
            }
            if (recentFiltered.isNotEmpty()) {
                item {
                    Text(
                        Lang.t("Recent chats"),
                        style = MaterialTheme.typography.labelMedium,
                        color = accentColor,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                itemsIndexed(recentFiltered) { _, (jid, name, _) ->
                    val isSel = jid in sel
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable { sel = if (isSel) sel - jid else sel + jid }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(jid, name, dpCache, 44.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(jid.substringBefore("@"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Box(
                            Modifier.size(24.dp).clip(CircleShape)
                                .background(if (isSel) accentColor else Color.Transparent)
                                .border(1.5.dp, if (isSel) accentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSel) AyxIcon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
            if (otherFiltered.isNotEmpty()) {
                item {
                    Text(
                        Lang.t("Saved contacts"),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }
                itemsIndexed(otherFiltered) { _, (jid, name, _) ->
                    val isSel = jid in sel
                    Row(
                        Modifier.fillMaxWidth()
                            .clickable { sel = if (isSel) sel - jid else sel + jid }
                            .padding(horizontal = 16.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Avatar(jid, name, dpCache, 44.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f)) {
                            Text(name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(jid.substringBefore("@"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Box(
                            Modifier.size(24.dp).clip(CircleShape)
                                .background(if (isSel) accentColor else Color.Transparent)
                                .border(1.5.dp, if (isSel) accentColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSel) AyxIcon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(15.dp))
                        }
                    }
                }
            }
        }
        FloatingActionButton(
            onClick = { onDone(sel) },
            containerColor = accentColor,
            contentColor = Color.White,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.align(Alignment.BottomEnd).padding(18.dp),
        ) {
            AyxIcon(Icons.Filled.Check, "done")
        }
    }
}


@Composable
internal fun AudienceSheet(contacts: List<DeviceContact>, dpCache: MutableMap<String, ImageBitmap?>, audienceIn: String, selectedIn: Set<String>, onDone: (String, Set<String>) -> Unit) {
    var aud by remember { mutableStateOf(audienceIn) }
    var sel by remember { mutableStateOf(selectedIn) }
    var fullPickerMode by remember { mutableStateOf<String?>(null) }

    if (fullPickerMode != null) {
        val mode = fullPickerMode!!
        val pickerTitle = if (mode == "except") "Hide status from…" else "Only share with…"
        val pickerAccent = if (mode == "except") AYX_RED else AYX_GREEN
        ActivityContactPicker(onBack = { fullPickerMode = null }) {
            FullScreenContactPicker(
                title = pickerTitle,
                subtitle = if (mode == "except") Lang.t("0 contacts excluded") else Lang.t("0 contacts"),
                contacts = contacts,
                dpCache = dpCache,
                initialSelected = sel,
                accentColor = pickerAccent,
                onBack = { fullPickerMode = null },
                onDone = { picked ->
                    aud = mode
                    sel = picked
                    fullPickerMode = null
                    onDone(mode, picked)
                },
            )
        }
        return
    }

    // Bada center dialog nahi: header ke niche se smooth chhota box
    // dropdown, top se scale+fade khulta hai.
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val boxP by animateFloatAsState(if (shown) 1f else 0f, spring(dampingRatio = 0.82f, stiffness = 420f), label = "audBox")
    Dialog(
        onDismissRequest = { onDone(aud, sel) },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Box(Modifier.fillMaxSize().clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDone(aud, sel) }) {
        StyledSurface(
            shape = uiShapeFor(22), color = dialogBg(),
            modifier = Modifier.align(Alignment.TopCenter).padding(top = 72.dp, start = 16.dp, end = 16.dp)
                .widthIn(max = 320.dp).fillMaxWidth()
                .graphicsLayer {
                    scaleX = 0.92f + 0.08f * boxP
                    scaleY = 0.92f + 0.08f * boxP
                    translationY = (1f - boxP) * -14.dp.toPx()
                    alpha = boxP
                    transformOrigin = TransformOrigin(0.5f, 0f)
                }
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {},
        ) {
            Column(Modifier.padding(horizontal = 16.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(Lang.t("Choose audience"), fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(bottom = 4.dp))
                AudRadio(Lang.t("My contacts"), aud == "all") { aud = "all"; onDone("all", emptySet()) }
                Row(
                    Modifier.fillMaxWidth().clickable { fullPickerMode = "except" }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = aud == "except", onClick = { fullPickerMode = "except" })
                    Spacer(Modifier.width(6.dp))
                    Column(Modifier.weight(1f)) {
                        Text(Lang.t("My contacts except…"))
                        Text(if (aud == "except" && sel.isNotEmpty()) Lang.f("%s excluded · Edit >", sel.size) else Lang.t("Select people >"), style = MaterialTheme.typography.bodySmall, color = AYX_GREEN)
                    }
                }
                Row(
                    Modifier.fillMaxWidth().clickable { fullPickerMode = "only" }.padding(vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(selected = aud == "only", onClick = { fullPickerMode = "only" })
                    Spacer(Modifier.width(6.dp))
                    Column(Modifier.weight(1f)) {
                        Text(Lang.t("Only share with…"))
                        Text(if (aud == "only" && sel.isNotEmpty()) Lang.f("%s included · Edit >", sel.size) else Lang.t("Select people >"), style = MaterialTheme.typography.bodySmall, color = AYX_GREEN)
                    }
                }
            }
        }
        }
    }
}


@Composable
private fun AudRadio(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        RadioButton(selected = selected, onClick = onClick)
        Spacer(Modifier.width(6.dp))
        Text(Lang.t(label))
    }
}
