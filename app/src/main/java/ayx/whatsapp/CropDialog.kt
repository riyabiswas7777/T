package ayx.whatsapp

import android.content.Context
import android.graphics.BitmapFactory
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties

/**
 * V4: Simple photo crop dialog for status. Aspect-ratio presets with a live
 * center-crop preview. On Apply, the cropped JPEG bytes are returned (posted
 * via editedBytes, like AI edit).
 */
@Composable
internal fun PhotoCropDialog(ctx: android.content.Context, uri: android.net.Uri, onApply: (ByteArray) -> Unit, onCancel: () -> Unit, initialRatioIdx: Int = 0, maxEdgePx: Int = 0) {
    val ratios = listOf("Original" to 0f, "1:1" to 1f, "4:3" to 4f / 3f, "3:4" to 3f / 4f, "16:9" to 16f / 9f, "9:16" to 9f / 16f, "Custom" to -1f)
    var ratioIdx by remember(uri, initialRatioIdx) { mutableStateOf(initialRatioIdx.coerceIn(0, ratios.lastIndex)) }
    // Custom crop: normalized rect (l,t,r,b) user haath se drag/resize karta hai.
    var cropL by remember(uri) { mutableStateOf(0.1f) }
    var cropT by remember(uri) { mutableStateOf(0.1f) }
    var cropR by remember(uri) { mutableStateOf(0.9f) }
    var cropB by remember(uri) { mutableStateOf(0.9f) }
    val isCustom = ratios[ratioIdx].second < 0f
    var working by remember { mutableStateOf(true) }
    // Decode once (downsampled if huge).
    val bmp = remember(uri) {
        runCatching {
            val opts = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
            ctx.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, opts) }
            var sample = 1
            while (maxOf(opts.outWidth, opts.outHeight) / (sample * 2) >= 2048) sample *= 2
            val o2 = android.graphics.BitmapFactory.Options().apply { inSampleSize = sample }
            ctx.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, o2) }
        }.getOrNull()
    }
    // Center-crop to the selected ratio.
    fun cropped(src: android.graphics.Bitmap, ratio: Float): android.graphics.Bitmap {
        if (ratio <= 0f) return src
        val sw = src.width; val sh = src.height
        val targetRatio = ratio
        val srcRatio = sw.toFloat() / sh.toFloat()
        val (cw, ch) = if (srcRatio > targetRatio) {
            // Source is wider: crop width.
            val w = (sh * targetRatio).toInt(); w to sh
        } else {
            // Source is taller: crop height.
            val h = (sw / targetRatio).toInt(); sw to h
        }
        val x = (sw - cw) / 2; val y = (sh - ch) / 2
        return android.graphics.Bitmap.createBitmap(src, x.coerceAtLeast(0), y.coerceAtLeast(0), cw.coerceAtLeast(1), ch.coerceAtLeast(1))
    }
    val preview = remember(bmp, ratioIdx) {
        val b = bmp ?: return@remember null
        runCatching { if (isCustom) b.asImageBitmap() else cropped(b, ratios[ratioIdx].second).asImageBitmap() }.getOrNull()
    }
    fun customCropped(src: android.graphics.Bitmap): android.graphics.Bitmap {
        val x = (cropL * src.width).toInt().coerceIn(0, src.width - 1)
        val y = (cropT * src.height).toInt().coerceIn(0, src.height - 1)
        val w = ((cropR - cropL) * src.width).toInt().coerceIn(1, src.width - x)
        val h = ((cropB - cropT) * src.height).toInt().coerceIn(1, src.height - y)
        return android.graphics.Bitmap.createBitmap(src, x, y, w, h)
    }
    Dialog(onDismissRequest = onCancel, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Surface(Modifier.fillMaxSize(), color = Color.Black) {
            Column(Modifier.fillMaxSize().statusBarsPadding().displayCutoutPadding().navigationBarsPadding().padding(16.dp)) {
                AyxDarkModalHeader(
                    title = Lang.t("Crop Photo"),
                    onLeading = onCancel,
                    leadingIcon = { AyxIcon(Icons.AutoMirrored.Filled.ArrowBack, "Cancel", tint = Color.White) },
                )
                Spacer(Modifier.height(8.dp))
                Box(Modifier.fillMaxWidth().weight(1f).clip(uiShapeFor(16)).background(Color(0xFF111111)), contentAlignment = Alignment.Center) {
                    if (bmp == null) {
                        if (working) CircularProgressIndicator(color = Color.White)
                        else Text(Lang.t("Preview unavailable"), color = Color.White)
                    } else if (preview != null) {
                        Image(preview, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit)
                        if (isCustom) {
                            // Drag = box move, corner handles = resize. Box image ke upar normalized coords me.
                            BoxWithConstraints(Modifier.fillMaxSize()) {
                                val boxW = maxWidth; val boxH = maxHeight
                                val density = LocalDensity.current
                                // Fit letterbox: image container ke beech me hoti hai, crop rect image-space me hai.
                                val imgAspect = (bmp?.width ?: 1).toFloat() / (bmp?.height ?: 1).toFloat()
                                val contAspect = boxW.value / boxH.value
                                val fracW = if (imgAspect > contAspect) 1f else imgAspect / contAspect
                                val fracH = if (imgAspect > contAspect) contAspect / imgAspect else 1f
                                val offX = (1f - fracW) / 2f; val offY = (1f - fracH) / 2f
                                fun mapX(v: Float) = offX + v * fracW
                                fun mapY(v: Float) = offY + v * fracH
                                fun pxToNormX(px: Float) = px / with(density) { boxW.toPx() } / fracW
                                fun pxToNormY(px: Float) = px / with(density) { boxH.toPx() } / fracH
                                // dim outside
                                Box(Modifier.fillMaxWidth().height(boxH * mapY(cropT)).background(Color.Black.copy(alpha = 0.55f)))
                                Box(Modifier.fillMaxWidth().height(boxH * (1f - mapY(cropB))).align(Alignment.BottomCenter).background(Color.Black.copy(alpha = 0.55f)))
                                Box(Modifier.width(boxW * mapX(cropL)).height(boxH * (mapY(cropB) - mapY(cropT))).offset(y = boxH * mapY(cropT)).background(Color.Black.copy(alpha = 0.55f)))
                                Box(Modifier.width(boxW * (1f - mapX(cropR))).height(boxH * (mapY(cropB) - mapY(cropT))).offset(x = boxW * mapX(cropR), y = boxH * mapY(cropT)).background(Color.Black.copy(alpha = 0.55f)))
                                // crop box (move)
                                Box(
                                    Modifier.offset(x = boxW * mapX(cropL), y = boxH * mapY(cropT))
                                        .width(boxW * (mapX(cropR) - mapX(cropL))).height(boxH * (mapY(cropB) - mapY(cropT)))
                                        .border(2.dp, Color.White)
                                        .pointerInput(Unit) {
                                            detectDragGestures { change, drag ->
                                                change.consume()
                                                val dx = pxToNormX(drag.x).coerceIn(-cropL, 1f - cropR)
                                                val dy = pxToNormY(drag.y).coerceIn(-cropT, 1f - cropB)
                                                cropL += dx; cropR += dx; cropT += dy; cropB += dy
                                            }
                                        }
                                )
                                // corner handles (resize)
                                val corners = listOf(0 to 0, 1 to 0, 0 to 1, 1 to 1)
                                corners.forEach { (cx, cy) ->
                                    Box(
                                        Modifier.offset(
                                            x = boxW * mapX(if (cx == 0) cropL else cropR) - 14.dp,
                                            y = boxH * mapY(if (cy == 0) cropT else cropB) - 14.dp,
                                        ).size(28.dp).clip(CircleShape).background(Color.White)
                                            .pointerInput(cx, cy) {
                                                detectDragGestures { change, drag ->
                                                    change.consume()
                                                    if (cx == 0) cropL = (cropL + pxToNormX(drag.x)).coerceIn(0f, cropR - 0.08f)
                                                    else cropR = (cropR + pxToNormX(drag.x)).coerceIn(cropL + 0.08f, 1f)
                                                    if (cy == 0) cropT = (cropT + pxToNormY(drag.y)).coerceIn(0f, cropB - 0.08f)
                                                    else cropB = (cropB + pxToNormY(drag.y)).coerceIn(cropT + 0.08f, 1f)
                                                }
                                            }
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                // Aspect ratio chips.
                Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ratios.forEachIndexed { i, (label, _) ->
                        val sel = i == ratioIdx
                        TextButton(onClick = { ratioIdx = i },
                            modifier = Modifier.border(1.dp, if (sel) Color.White else Color.White.copy(alpha = 0.3f), uiShapeFor(16))
                                .background(if (sel) Color.White.copy(alpha = 0.15f) else Color.Transparent, uiShapeFor(16))) {
                            Text(Lang.t(label), color = Color.White, fontWeight = if (sel) FontWeight.Bold else FontWeight.Normal)
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
                Button(onClick = {
                    val b = bmp ?: return@Button
                    working = true
                    Thread {
                        try {
                            val croppedBmp = if (isCustom) customCropped(b) else cropped(b, ratios[ratioIdx].second)
                            val finalBmp = if (maxEdgePx > 0 && maxOf(croppedBmp.width, croppedBmp.height) > maxEdgePx) {
                                val scale = maxEdgePx.toFloat() / maxOf(croppedBmp.width, croppedBmp.height).toFloat()
                                android.graphics.Bitmap.createScaledBitmap(
                                    croppedBmp,
                                    (croppedBmp.width * scale).toInt().coerceAtLeast(1),
                                    (croppedBmp.height * scale).toInt().coerceAtLeast(1),
                                    true,
                                )
                            } else croppedBmp
                            val out = java.io.ByteArrayOutputStream()
                            finalBmp.compress(android.graphics.Bitmap.CompressFormat.JPEG, if (maxEdgePx > 0) 92 else 100, out)
                            val bytes = out.toByteArray()
                            android.os.Handler(android.os.Looper.getMainLooper()).post {
                                working = false
                                if (bytes.isNotEmpty()) onApply(bytes)
                                else onCancel()
                            }
                        } catch (_: Exception) {
                            android.os.Handler(android.os.Looper.getMainLooper()).post { working = false; onCancel() }
                        }
                    }.start()
                }, modifier = Modifier.fillMaxWidth(), enabled = bmp != null && !working) {
                    if (working && bmp == null) { CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp, color = Color.White); Spacer(Modifier.size(8.dp)) }
                    Text(Lang.t("Apply"))
                }
            }
        }
    }
    LaunchedEffect(bmp) { if (bmp != null) working = false }
}


internal val TRANSLATE_LANGS = listOf("English", "Hindi", "Spanish", "French", "German", "Portuguese", "Arabic", "Russian", "Punjabi", "Bengali", "Tamil", "Telugu", "Marathi", "Urdu")
