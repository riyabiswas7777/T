package ayx.whatsapp

import ayx.whatsapp.core.AyxMotion

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.net.Uri
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.withFrameMillis
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object AyxWhatsNewPrefs {
    private const val PREF = "ayx_session_meta"
    private const val KEY_SEEN_VER = "last_seen_version_code"

    /** Returns true if the installed app was upgraded since the user last saw the preview. */
    fun shouldShowAfterUpdate(ctx: Context): Boolean {
        val prefs = ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val cur = BuildConfig.VERSION_CODE
        val prev = prefs.getInt(KEY_SEEN_VER, -1)
        if (prev < 0) {
            prefs.edit().putInt(KEY_SEEN_VER, cur).apply()
            return false
        }
        return cur > prev
    }

    fun markSeen(ctx: Context) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE)
            .edit()
            .putInt(KEY_SEEN_VER, BuildConfig.VERSION_CODE)
            .apply()
    }
}

private fun drawableToImageBitmap(d: Drawable, sizePx: Int = 160): ImageBitmap {
    val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    d.setBounds(0, 0, sizePx, sizePx)
    d.draw(canvas)
    return bmp.asImageBitmap()
}

@Composable
internal fun ActiveAppIconTile(sizeDp: Int = 64) {
    val ctx = LocalContext.current
    val iconBmp = remember(ctx) {
        runCatching {
            val d = ctx.packageManager.getApplicationIcon(ctx.packageName)
            drawableToImageBitmap(d, 192)
        }.getOrNull()
    }
    Box(
        Modifier
            .size(sizeDp.dp)
            .clip(RoundedCornerShape((sizeDp * 0.28f).dp))
            .background(Color.White)
            .padding(2.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (iconBmp != null) {
            Image(
                iconBmp,
                contentDescription = "WhatsAyX",
                modifier = Modifier.size((sizeDp - 4).dp).clip(RoundedCornerShape((sizeDp * 0.24f).dp)),
            )
        } else {
            AyxIcon(Icons.Filled.SystemUpdate, null, tint = Color(0xFF141518), modifier = Modifier.size((sizeDp * 0.52f).dp))
        }
    }
}

/**
 * Animated morphing white loading shape drawn behind the app logo in
 * What's New dialog, Updates hero card, and Gateway update dialog.
 */
@Composable
internal fun AyxHeroMorphEmblem(
    badgeSizeDp: Int,
    iconSizeDp: Int,
    color: Color = Color.White,
    fast: Boolean = false,
    content: @Composable () -> Unit = { ActiveAppIconTile(iconSizeDp) },
) {
    val ctx = LocalContext.current
    val reduce = AyxMotion.isReducedMotion(ctx)
    val shapeSet = if (AyxUiPrefs.loadingShapesEnabled.value) AyxUiPrefs.loadingShapes.intValue else 2 // Cookies fallback
    var elapsedMs by remember { mutableLongStateOf(0L) }
    if (!reduce) {
        LaunchedEffect(shapeSet, fast) {
            val start = withFrameMillis { it }
            val speed = if (fast) 1.55f else 0.72f
            while (true) {
                withFrameMillis { now ->
                    elapsedMs = ((now - start) * speed).toLong()
                }
            }
        }
    }
    val path = remember { Path() }
    Box(
        modifier = Modifier.size(badgeSizeDp.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.matchParentSize()) {
            AyxLoadingShapes.writePath(
                out = path,
                cx = size.width * 0.5f,
                cy = size.height * 0.5f,
                radius = size.minDimension * 0.50f,
                elapsedMs = elapsedMs,
                setIndex = shapeSet,
            )
            drawPath(path, color = color)
        }
        content()
    }
}

private fun highlightIconFor(key: String): ImageVector = when (key.lowercase()) {
    "speed", "fast", "perf" -> Icons.Filled.Speed
    "security", "shield", "lock" -> Icons.Filled.Security
    "theme", "ui", "style", "palette" -> Icons.Filled.Palette
    "image", "media", "photo" -> Icons.Filled.Image
    "chat", "msg", "message" -> Icons.Filled.ChatBubbleOutline
    "update", "download" -> Icons.Filled.SystemUpdate
    else -> Icons.Filled.AutoAwesome
}

private fun highlightBadgeShape(idx: Int): AyxBadgeShape = when (idx % 3) {
    0 -> AyxBadgeShape.COOKIE_9
    1 -> AyxBadgeShape.CLOVER_4
    else -> AyxBadgeShape.PENTAGON
}

private fun defaultHighlights(): List<AyxUpdate.Highlight> = listOf(
    AyxUpdate.Highlight("Blurred media tap-to-download with single right-side button", "Tap blurred previews to download directly in chat.", "image"),
    AyxUpdate.Highlight("Redesigned Sound & Track my partner under Appearance", "Custom received, send & notification sounds plus clean online timeline.", "spark"),
    AyxUpdate.Highlight("Targeted gateway updates & smoother Settings headers", "Per-user pending gateway update controls and split-free glass blur.", "chat"),
    AyxUpdate.Highlight("Inline deleted message tags & expandable See more text", "Keep anti-delete text intact with custom emoji/text/color next to timestamps.", "security"),
    AyxUpdate.Highlight("8 new Look & Feel color palettes & unified color pickers", "Midnight Gold, Crimson Noir, Cyber Mint, Nordic Slate, and more.", "palette"),
)

/**
 * Premium release & "What's New" dialog with light scalloped hero banner,
 * badge highlights, smooth expandable changelog ("See all changes"), white pill CTA,
 * and dual bottom text actions ("Check again" | "Gateway check").
 */
@Composable
fun AyxWhatsNewDialog(
    info: AyxUpdate.Info? = null,
    onDismiss: () -> Unit,
    onCheckAgain: (() -> Unit)? = null,
    onCheckGateway: (() -> Unit)? = null,
    mandatory: Boolean = false,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val versionLabel = info?.versionName?.ifBlank { BuildConfig.VERSION_NAME } ?: BuildConfig.VERSION_NAME
    val hasNewer = mandatory || (info != null && info.versionCode > BuildConfig.VERSION_CODE)
    val maxDialogH = (LocalConfiguration.current.screenHeightDp * 0.72f).dp.coerceIn(420.dp, 600.dp)
    val highlights = remember(info) {
        when {
            info != null && info.highlights.isNotEmpty() -> info.highlights
            info != null && info.changelog.isNotBlank() -> {
                info.changelog.lines()
                    .map { it.trim().removePrefix("•").removePrefix("-").trim() }
                    .filter { it.isNotBlank() }
                    .map { line -> AyxUpdate.Highlight(line) }
            }
            else -> defaultHighlights()
        }
    }

    var expanded by remember { mutableStateOf(false) }
    var dialogChecking by remember { mutableStateOf(false) }
    var dialogStatusMsg by remember { mutableStateOf("") }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    val scale by animateFloatAsState(
        targetValue = if (shown) 1f else 0.90f,
        animationSpec = spring(dampingRatio = 0.78f, stiffness = Spring.StiffnessMediumLow),
        label = "wnScale",
    )
    val alpha by animateFloatAsState(if (shown) 1f else 0f, tween(220), label = "wnAlpha")

    val dark = scheme.surface.luminance() < 0.5f
    val sheetBg = AyxCustomThemeStore.settingsUiColorOrNull() ?: if (dark) Color(0xFF141518) else Color(0xFFFFFFFF)
    val txtCol = AyxCustomThemeStore.settingsTextColorOrNull() ?: if (dark) Color(0xFFF3F4F6) else Color(0xFF141518)
    val subCol = txtCol.copy(alpha = 0.68f)
    val heroBg = if (dark) Color(0xFFC5C7CC) else Color(0xFFE4E7EC)
    val ctaBg = if (dark) Color.White else Color(0xFF141518)
    val ctaFg = if (dark) Color(0xFF141518) else Color.White

    Dialog(
        onDismissRequest = { if (!mandatory) onDismiss() },
        properties = DialogProperties(
            dismissOnBackPress = !mandatory,
            dismissOnClickOutside = !mandatory,
            usePlatformDefaultWidth = false,
        ),
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 400.dp)
                .heightIn(max = maxDialogH)
                .padding(horizontal = 20.dp)
                .graphicsLayer {
                    scaleX = scale; scaleY = scale
                    this.alpha = alpha
                },
            shape = RoundedCornerShape(28.dp),
            color = sheetBg,
            border = BorderStroke(1.dp, txtCol.copy(alpha = 0.08f)),
            tonalElevation = 0.dp,
        ) {
            Column(Modifier.fillMaxWidth()) {
                // Scrollable upper content (hero banner + title + changelog) so the footer Download button
                // ALWAYS stays pinned & visible on screen, never pushed off-screen!
                Column(
                    Modifier
                        .weight(1f, fill = false)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .animateContentSize(spring(dampingRatio = 0.85f, stiffness = 380f)),
                ) {
                // Hero banner with corner scalloped watermarks, "Stable" pill, external button & centered emblem.
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, top = 10.dp)
                        .height(136.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(heroBg),
                ) {
                    // Subtle decorative corner shapes
                    Box(
                        Modifier
                            .size(92.dp)
                            .offset(x = (-24).dp, y = (-26).dp)
                            .clip(ayxBadgeShape(AyxBadgeShape.CLOVER_4))
                            .background(Color.White.copy(alpha = 0.22f)),
                    )
                    Box(
                        Modifier
                            .size(72.dp)
                            .align(Alignment.TopEnd)
                            .offset(x = (-62).dp, y = (-16).dp)
                            .clip(ayxBadgeShape(AyxBadgeShape.COOKIE_4))
                            .background(Color.White.copy(alpha = 0.16f)),
                    )
                    Box(
                        Modifier
                            .size(86.dp)
                            .align(Alignment.BottomEnd)
                            .offset(x = 18.dp, y = 24.dp)
                            .clip(ayxBadgeShape(AyxBadgeShape.COOKIE_6))
                            .background(Color.White.copy(alpha = 0.18f)),
                    )
                    Box(
                        Modifier
                            .size(56.dp)
                            .align(Alignment.BottomStart)
                            .offset(x = 58.dp, y = 14.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.08f)),
                    )

                    // Top-left Stable / Update pill
                    Surface(
                        shape = CircleShape,
                        color = if (hasNewer) AYX_GREEN else Color(0xFF191B1F),
                        modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
                    ) {
                        Text(
                            if (hasNewer) Lang.t("New build") else Lang.t("Stable"),
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }

                    // Top-right external link icon
                    Surface(
                        onClick = {
                            val target = info?.apkUrl?.takeIf { it.isNotBlank() } ?: "https://imayx.in/whatsayx"
                            runCatching {
                                ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(target)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            }
                        },
                        shape = CircleShape,
                        color = Color(0x9934373D),
                        modifier = Modifier.align(Alignment.TopEnd).padding(12.dp).size(36.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            AyxIcon(Icons.Filled.OpenInNew, "open", tint = Color.White, modifier = Modifier.size(18.dp))
                        }
                    }

                    // Centered animated morphing white loading shape holding the active app icon
                    Box(Modifier.align(Alignment.Center)) {
                        AyxHeroMorphEmblem(
                            badgeSizeDp = 88,
                            iconSizeDp = 48,
                            color = Color.White,
                            fast = dialogChecking,
                        )
                    }
                }

                // Body content
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(
                            if (hasNewer) Lang.t("Software update") else Lang.t("You're up to date"),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = txtCol,
                        )
                        Text(
                            if (hasNewer) Lang.f("WhatsAyX %s is available. Update required to continue.", versionLabel)
                            else Lang.f("No newer build than WhatsAyX %s. Here's what's in it.", versionLabel),
                            style = MaterialTheme.typography.bodySmall,
                            color = subCol,
                        )
                    }

                    Text(
                        Lang.t("What's new"),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = txtCol,
                    )

                    val visibleRows = if (expanded) highlights else highlights.take(3)
                    Column(
                        Modifier.fillMaxWidth().animateContentSize(spring(dampingRatio = 0.85f, stiffness = 400f)),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        visibleRows.forEachIndexed { idx, hl ->
                            Row(
                                Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    Modifier
                                        .size(40.dp)
                                        .clip(ayxBadgeShape(highlightBadgeShape(idx)))
                                        .background(if (dark) Color(0xFF3E4148 + (idx % 3) * 0x101012).copy(alpha = 0.85f) else Color(0xFFE6E9EF)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    AyxIcon(highlightIconFor(hl.icon), null, tint = txtCol.copy(alpha = 0.90f), modifier = Modifier.size(18.dp))
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                                    Text(
                                        Lang.t(hl.title),
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = txtCol,
                                    )
                                    if (expanded && hl.desc.isNotBlank()) {
                                        Text(
                                            Lang.t(hl.desc),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = subCol,
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (highlights.size > 3 || (info?.changelog?.isNotBlank() == true && info.highlights.isEmpty())) {
                        Row(
                            Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { expanded = !expanded }
                                .padding(vertical = 4.dp, horizontal = 2.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Text(
                                if (expanded) Lang.t("Show less") else Lang.f("See all changes (%s)", highlights.size),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = txtCol,
                            )
                            AyxIcon(
                                if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                                null,
                                tint = txtCol,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
                } // end scrollable content

                // Pinned bottom footer — Download button ALWAYS visible! (Zero Source code / Donate buttons!)
                HorizontalDivider(color = txtCol.copy(alpha = 0.08f))
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    // Big full-width primary pill button (downloads APK in external browser)
                    Button(
                        onClick = {
                            if (hasNewer && info != null && info.apkUrl.isNotBlank()) {
                                runCatching {
                                    ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.apkUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                }
                            } else if (!mandatory) {
                                onDismiss()
                            }
                        },
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = ctaBg, contentColor = ctaFg),
                        modifier = Modifier.fillMaxWidth().height(50.dp),
                    ) {
                        Text(
                            if (hasNewer) Lang.t("Download update") else Lang.t("Done"),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }

                    // Fixed-height smooth status slot so checking never jumps dialog height up/down
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = 20.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        AnimatedContent(
                            targetState = Triple(dialogChecking, dialogStatusMsg, hasNewer),
                            transitionSpec = {
                                (fadeIn(tween(200)) + slideInVertically(tween(200)) { it / 3 }) togetherWith
                                    (fadeOut(tween(140)) + slideOutVertically(tween(140)) { -it / 3 }) using
                                    SizeTransform(clip = false) { _, _ -> spring(dampingRatio = 0.86f, stiffness = 380f) }
                            },
                            label = "wnCheckSlot",
                        ) { (checking, msg, _) ->
                            when {
                                checking -> Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    AyxLoadingIndicator(size = 16.dp, color = txtCol)
                                    Text(Lang.t("Checking…"), style = MaterialTheme.typography.labelMedium, color = subCol)
                                }
                                msg.isNotBlank() -> Text(
                                    msg,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AYX_GREEN,
                                    fontWeight = FontWeight.Medium,
                                )
                                else -> Spacer(Modifier.height(1.dp))
                            }
                        }
                    }

                    // Dual bottom actions: Check again | Gateway check
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            enabled = !dialogChecking,
                            onClick = {
                                if (onCheckAgain != null) onCheckAgain()
                                else scope.launch {
                                    dialogChecking = true
                                    dialogStatusMsg = ""
                                    val res = withContext(Dispatchers.IO) { AyxUpdate.fetch() }
                                    delay(300L)
                                    dialogChecking = false
                                    dialogStatusMsg = if (res != null && res.versionCode > BuildConfig.VERSION_CODE) {
                                        Lang.f("Update v%s available", res.versionName)
                                    } else Lang.t("You're up to date")
                                }
                            },
                        ) {
                            Text(Lang.t("Check again"), color = txtCol, fontWeight = FontWeight.Medium)
                        }
                        if (!mandatory) {
                            Spacer(Modifier.width(12.dp))
                            TextButton(
                                enabled = !dialogChecking,
                                onClick = {
                                    if (onCheckGateway != null) onCheckGateway()
                                    else scope.launch {
                                        dialogChecking = true
                                        dialogStatusMsg = ""
                                        val ok = withContext(Dispatchers.IO) { AyxGatewayConfig.sync(ctx, force = false) }
                                        delay(260L)
                                        dialogChecking = false
                                        val hasPend = AyxGatewayConfig.pendingUpdate.value != null
                                        dialogStatusMsg = when {
                                            hasPend -> Lang.t("Gateway update pending — open Updates")
                                            ok -> Lang.t("Gateway config is up to date")
                                            else -> Lang.t("Gateway already up to date")
                                        }
                                    }
                                },
                            ) {
                                Text(Lang.t("Gateway check"), color = txtCol, fontWeight = FontWeight.Medium)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Settings -> Updates sub-page with smooth animated loading on open,
 * SEPARATE App update check & Gateway update check buttons, pending gateway card,
 * and premium What's New preview sheet.
 */
@Composable
fun UpdatesSettingsPage() {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val dark = scheme.surface.luminance() < 0.5f

    var appLoading by remember { mutableStateOf(true) }
    var gwLoading by remember { mutableStateOf(false) }
    var gwMessage by remember { mutableStateOf("") }
    var remote by remember { mutableStateOf<AyxUpdate.Info?>(null) }
    var error by remember { mutableStateOf("") }
    var showPreview by remember { mutableStateOf(false) }
    var contentShown by remember { mutableStateOf(false) }

    fun checkAppNow() {
        appLoading = true
        error = ""
        scope.launch {
            val res = withContext(Dispatchers.IO) { AyxUpdate.fetch() }
            delay(220L) // smooth settle instead of jarring flash
            appLoading = false
            remote = res
            if (res == null) error = "Could not reach release server. Check your connection and try again."
        }
    }

    fun checkGatewayNow() {
        gwLoading = true
        gwMessage = ""
        scope.launch {
            val ok = withContext(Dispatchers.IO) { AyxGatewayConfig.sync(ctx, force = false) }
            delay(200L)
            gwLoading = false
            val pend = AyxGatewayConfig.pendingUpdate.value
            gwMessage = when {
                pend != null -> Lang.f("Pending targeted gateway update v%s ready below.", pend.configVersion)
                ok -> Lang.t("Gateway config synced & up to date.")
                else -> Lang.t("No newer gateway update assigned to this device.")
            }
        }
    }

    LaunchedEffect(Unit) {
        contentShown = true
        checkAppNow()
    }

    val cardAlpha by animateFloatAsState(if (contentShown) 1f else 0f, tween(280), label = "updFade")
    val cardShift by animateFloatAsState(if (contentShown) 0f else 18f, spring(dampingRatio = 0.85f, stiffness = 360f), label = "updRise")

    val installedCode = BuildConfig.VERSION_CODE
    val installedName = BuildConfig.VERSION_NAME
    val info = remote
    val hasNewer = info != null && info.versionCode > installedCode
    val updCardBg = AyxCustomThemeStore.settingsUiColorOrNull() ?: if (dark) Color(0xFF141518) else scheme.surfaceContainer
    val updCardTxt = AyxCustomThemeStore.settingsTextColorOrNull() ?: scheme.onSurface
    val updSub = updCardTxt.copy(alpha = 0.66f)
    val updBorder = BorderStroke(1.dp, updCardTxt.copy(alpha = 0.08f))
    val heroBg = if (dark) Color(0xFFC5C7CC) else Color(0xFFE4E7EC)

    Column(
        Modifier
            .fillMaxWidth()
            .graphicsLayer { alpha = cardAlpha; translationY = cardShift }
            .animateContentSize(spring(dampingRatio = 0.84f, stiffness = 380f)),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Hero card mirroring the sleek release sheet aesthetic
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = updCardBg,
            border = updBorder,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.fillMaxWidth()) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 10.dp, top = 10.dp)
                        .height(140.dp)
                        .clip(RoundedCornerShape(22.dp))
                        .background(heroBg),
                ) {
                    Box(
                        Modifier.size(84.dp).offset(x = (-22).dp, y = (-22).dp)
                            .clip(ayxBadgeShape(AyxBadgeShape.CLOVER_4))
                            .background(Color.White.copy(alpha = 0.22f)),
                    )
                    Box(
                        Modifier.size(72.dp).align(Alignment.BottomEnd).offset(x = 18.dp, y = 20.dp)
                            .clip(ayxBadgeShape(AyxBadgeShape.COOKIE_6))
                            .background(Color.White.copy(alpha = 0.18f)),
                    )
                    Surface(
                        shape = CircleShape,
                        color = if (hasNewer) AYX_GREEN else Color(0xFF191B1F),
                        modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
                    ) {
                        Text(
                            if (appLoading) Lang.t("Checking…")
                            else if (hasNewer) Lang.t("Update available")
                            else Lang.t("Stable"),
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                        )
                    }
                    Box(Modifier.align(Alignment.Center)) {
                        AyxHeroMorphEmblem(
                            badgeSizeDp = 92,
                            iconSizeDp = 48,
                            color = Color.White,
                            fast = appLoading || gwLoading,
                        )
                    }
                }
                Column(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    AnimatedContent(
                        targetState = Triple(appLoading, hasNewer, info?.versionName.orEmpty()),
                        transitionSpec = {
                            fadeIn(tween(220)) togetherWith fadeOut(tween(150)) using
                                SizeTransform(clip = false) { _, _ -> spring(dampingRatio = 0.88f, stiffness = 400f) }
                        },
                        label = "updTitle",
                    ) { (loading, newer, ver) ->
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                when {
                                    loading -> Lang.t("Checking for updates…")
                                    newer && ver.isNotBlank() -> Lang.f("WhatsAyX v%s ready", ver)
                                    info != null -> Lang.t("You're up to date")
                                    else -> Lang.t("WhatsAyX")
                                },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = updCardTxt,
                            )
                            Text(
                                "Installed: v$installedName ($installedCode)" +
                                    if (!loading && ver.isNotBlank()) " · Latest v$ver" else "",
                                style = MaterialTheme.typography.bodySmall,
                                color = updSub,
                            )
                        }
                    }
                    // Fixed minimum height slot prevents the card from jumping down & snapping back up
                    // whenever App update or Gateway update starts/stops checking.
                    Box(
                        Modifier.fillMaxWidth().heightIn(min = 38.dp),
                        contentAlignment = Alignment.CenterStart,
                    ) {
                        val slotState = when {
                            appLoading -> 1
                            gwLoading -> 2
                            error.isNotBlank() -> 3
                            gwMessage.isNotBlank() -> 4
                            else -> 0
                        }
                        AnimatedContent(
                            targetState = slotState,
                            transitionSpec = {
                                (fadeIn(tween(220)) + slideInVertically(tween(220)) { it / 4 }) togetherWith
                                    (fadeOut(tween(150)) + slideOutVertically(tween(150)) { -it / 4 }) using
                                    SizeTransform(clip = false) { _, _ -> spring(dampingRatio = 0.86f, stiffness = 360f) }
                            },
                            label = "updStatusSlot",
                        ) { st ->
                            when (st) {
                                1 -> Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    AyxLoadingIndicator(size = 24.dp, color = updCardTxt)
                                    Text(Lang.t("Contacting release server…"), style = MaterialTheme.typography.labelMedium, color = updSub)
                                }
                                2 -> Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    AyxLoadingIndicator(size = 24.dp, color = AYX_GREEN)
                                    Text(Lang.t("Checking gateway update…"), style = MaterialTheme.typography.labelMedium, color = updSub)
                                }
                                3 -> Text(Lang.t(error), style = MaterialTheme.typography.bodySmall, color = scheme.error)
                                4 -> Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = AYX_GREEN.copy(alpha = 0.14f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(gwMessage, style = MaterialTheme.typography.labelMedium, color = AYX_GREEN, modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp))
                                }
                                else -> Text(
                                    Lang.t("Tap a button below to check again."),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = updSub.copy(alpha = 0.65f),
                                )
                            }
                        }
                    }
                }
            }
        }

        // Targeted per-user gateway update pushed from Admin Panel ("Update pending" card).
        val gwPending = AyxGatewayConfig.pendingUpdate.value
        val gwApplying = AyxGatewayConfig.applying.value
        if (gwPending != null) {
            Surface(
                shape = RoundedCornerShape(26.dp),
                color = updCardBg,
                border = BorderStroke(1.dp, AYX_GREEN.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Box(
                            Modifier.size(40.dp).clip(RoundedCornerShape(12.dp)).background(AYX_GREEN.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center,
                        ) {
                            AyxIcon(Icons.Filled.SystemUpdate, null, tint = AYX_GREEN, modifier = Modifier.size(22.dp))
                        }
                        Column(Modifier.weight(1f)) {
                            Text(Lang.t("Gateway update pending"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = updCardTxt)
                            Text(
                                if (gwPending.waVersionLabel.isNotBlank()) "Config v${gwPending.configVersion} · WA ${gwPending.waVersionLabel}"
                                else "Config v${gwPending.configVersion}",
                                style = MaterialTheme.typography.labelSmall,
                                color = AYX_GREEN,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                    if (gwPending.note.isNotBlank()) {
                        Text(gwPending.note, style = MaterialTheme.typography.bodySmall, color = updSub)
                    }
                    Button(
                        onClick = {
                            scope.launch {
                                val ok = withContext(Dispatchers.IO) { AyxGatewayConfig.applyPending(ctx) }
                                if (ok) {
                                    withContext(Dispatchers.IO) { GatewayClient.reconnect() }
                                    AyxToast.show(ctx, Lang.t("Gateway updated & reconnecting"), android.widget.Toast.LENGTH_SHORT)
                                } else {
                                    AyxToast.show(ctx, Lang.t("Gateway update failed — retry"), android.widget.Toast.LENGTH_SHORT)
                                }
                            }
                        },
                        enabled = !gwApplying,
                        shape = CircleShape,
                        colors = ButtonDefaults.buttonColors(containerColor = AYX_GREEN, contentColor = Color.White),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) {
                        Text(if (gwApplying) Lang.t("Applying…") else Lang.t("Apply gateway update"), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // TWO SEPARATE buttons: App Update check + Gateway Update check
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = { checkAppNow() },
                enabled = !appLoading,
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (dark) Color.White else Color(0xFF141518),
                    contentColor = if (dark) Color(0xFF141518) else Color.White,
                ),
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                if (appLoading) {
                    AyxLoadingIndicator(size = 18.dp, color = if (dark) Color(0xFF141518) else Color.White)
                } else {
                    AyxIcon(Icons.Filled.Refresh, null, modifier = Modifier.size(17.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text(Lang.t("App update"), fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
            OutlinedButton(
                onClick = { checkGatewayNow() },
                enabled = !gwLoading,
                shape = CircleShape,
                border = BorderStroke(1.dp, updCardTxt.copy(alpha = 0.22f)),
                modifier = Modifier.weight(1f).height(48.dp),
            ) {
                if (gwLoading) {
                    AyxLoadingIndicator(size = 18.dp, color = updCardTxt)
                } else {
                    AyxIcon(Icons.Filled.SystemUpdate, null, tint = updCardTxt, modifier = Modifier.size(17.dp))
                }
                Spacer(Modifier.width(6.dp))
                Text(Lang.t("Gateway update"), color = updCardTxt, fontWeight = FontWeight.SemiBold, maxLines = 1)
            }
        }

        if (hasNewer && info != null) {
            Button(
                onClick = {
                    runCatching {
                        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.apkUrl)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                },
                shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = AYX_GREEN, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(50.dp),
            ) {
                AyxIcon(Icons.Filled.Download, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(Lang.f("Download WhatsAyX v%s", info.versionName), fontWeight = FontWeight.Bold)
            }
        }

        HorizontalDivider(color = updCardTxt.copy(alpha = 0.08f))

        TextButton(
            onClick = { showPreview = true },
            modifier = Modifier.fillMaxWidth(),
        ) {
            AyxIcon(Icons.Filled.AutoAwesome, null, modifier = Modifier.size(17.dp))
            Spacer(Modifier.width(8.dp))
            Text(Lang.t("Preview What's New dialog"), fontWeight = FontWeight.SemiBold)
        }
    }

    if (showPreview) {
        AyxWhatsNewDialog(
            info = info,
            onDismiss = { showPreview = false },
            onCheckAgain = { showPreview = false; checkAppNow() },
            onCheckGateway = { showPreview = false; checkGatewayNow() },
        )
    }
}

/**
 * Dialog shown when Admin Panel pushes a targeted gateway update specifically to this user.
 * Dismissing keeps it visible as "Gateway update pending" inside Settings -> Updates.
 */
@Composable
fun AyxGatewayUpdateDialog(
    pending: AyxGatewayConfig.PendingGatewayUpdate,
    onLater: () -> Unit,
) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val scheme = MaterialTheme.colorScheme
    val applying = AyxGatewayConfig.applying.value
    val cardBg = AyxCustomThemeStore.settingsUiColorOrNull() ?: dialogBg()
    val cardTxt = AyxCustomThemeStore.settingsTextColorOrNull() ?: scheme.onSurface
    val cardSub = cardTxt.copy(alpha = 0.68f)

    Dialog(
        onDismissRequest = onLater,
        properties = DialogProperties(usePlatformDefaultWidth = false),
    ) {
        Surface(
            shape = RoundedCornerShape(26.dp),
            color = cardBg,
            border = BorderStroke(1.dp, AYX_GREEN.copy(alpha = 0.35f)),
            tonalElevation = 0.dp,
            modifier = Modifier.fillMaxWidth().widthIn(max = 420.dp).padding(horizontal = 22.dp),
        ) {
            Column(
                Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                AyxHeroMorphEmblem(
                    badgeSizeDp = 76,
                    iconSizeDp = 42,
                    color = Color.White,
                    fast = applying,
                ) {
                    Box(
                        Modifier.size(44.dp).clip(CircleShape).background(AYX_GREEN.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center,
                    ) {
                        AyxIcon(Icons.Filled.SystemUpdate, null, tint = AYX_GREEN, modifier = Modifier.size(24.dp))
                    }
                }
                Text(Lang.t("Gateway update pending"), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = cardTxt, textAlign = TextAlign.Center)
                Surface(shape = CircleShape, color = cardTxt.copy(alpha = 0.08f)) {
                    Text(
                        if (pending.waVersionLabel.isNotBlank()) "Config v${pending.configVersion} · WA ${pending.waVersionLabel}"
                        else "Config v${pending.configVersion}",
                        style = MaterialTheme.typography.labelMedium,
                        color = AYX_GREEN,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
                Text(
                    pending.note.ifBlank { Lang.t("A targeted WhatsApp connection update was pushed for your device. Tap Update now to apply and reconnect.") },
                    style = MaterialTheme.typography.bodySmall,
                    color = cardSub,
                    textAlign = TextAlign.Center,
                )
                Button(
                    onClick = {
                        scope.launch {
                            val ok = withContext(Dispatchers.IO) { AyxGatewayConfig.applyPending(ctx) }
                            if (ok) {
                                withContext(Dispatchers.IO) { GatewayClient.reconnect() }
                                AyxToast.show(ctx, Lang.t("Gateway updated & reconnecting"), android.widget.Toast.LENGTH_SHORT)
                            } else {
                                AyxToast.show(ctx, Lang.t("Gateway update failed — retry"), android.widget.Toast.LENGTH_SHORT)
                            }
                        }
                    },
                    enabled = !applying,
                    shape = CircleShape,
                    colors = ButtonDefaults.buttonColors(containerColor = AYX_GREEN, contentColor = Color.White),
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Text(if (applying) Lang.t("Applying…") else Lang.t("Update now"), fontWeight = FontWeight.Bold)
                }
                TextButton(onClick = onLater, enabled = !applying) {
                    Text(Lang.t("Later"), color = cardSub)
                }
            }
        }
    }
}
