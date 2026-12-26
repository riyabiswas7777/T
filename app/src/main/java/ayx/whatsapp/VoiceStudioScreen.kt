package ayx.whatsapp

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Handler
import android.os.Looper
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import java.io.File

private val VS_RED = Color(0xFFFF5A5A)

/**
 * Settings -> Voice Studio
 * On-device Kokoro int8 multi-lang v1.0 (Sherpa-ONNX v1.13.8 with espeak-ng).
 * One downloadable pack unlocks both soft real-human voices (Heart Female & Michael Male)
 * with global language support + device-TTS fallback for scripts outside Kokoro.
 */
@Composable
internal fun VoiceStudioScreen(ctx: Context, topInset: Dp = 0.dp) {
    LaunchedEffect(Unit) { VoiceStudio.init(ctx) }
    val scope = rememberCoroutineScope()
    val selectedId by VoiceStudio.selectedVoiceId
    val speed by VoiceStudio.speechSpeed
    val packInstalled by VoiceStudio.packInstalled
    val downloading by VoiceStudio.downloading
    val dlProgress by VoiceStudio.downloadProgress
    val dlStatus by VoiceStudio.downloadStatus

    var previewText by remember { mutableStateOf("Namaste! Yeh meri soft real human global voice hai.") }
    var generating by remember { mutableStateOf(false) }
    var playingId by remember { mutableStateOf<String?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }

    val player = remember { MediaPlayer() }
    fun stopAudio() {
        runCatching {
            player.setVolume(0f, 0f)
            if (player.isPlaying) player.pause()
            player.stop()
        }
        playingId = null
    }
    DisposableEffect(Unit) {
        onDispose {
            runCatching { player.setVolume(0f, 0f); if (player.isPlaying) player.pause() }
            Handler(Looper.getMainLooper()).postDelayed({
                runCatching { player.stop(); player.release() }
            }, 220L)
        }
    }

    fun playWav(file: File, tag: String) {
        runCatching {
            player.reset()
            player.setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .build()
            )
            player.setDataSource(file.absolutePath)
            player.setOnPreparedListener {
                playingId = tag
                it.start()
            }
            player.setOnCompletionListener { playingId = null }
            player.setOnErrorListener { _, _, _ ->
                playingId = null
                AyxToast.show(ctx, Lang.t("Playback failed"), Toast.LENGTH_SHORT)
                true
            }
            player.prepareAsync()
        }.onFailure {
            playingId = null
            AyxToast.show(ctx, Lang.t("Playback failed"), Toast.LENGTH_SHORT)
        }
    }

    fun speak(voice: VoiceStudioVoice, text: String, tag: String) {
        if (playingId == tag) { stopAudio(); return }
        stopAudio()
        generating = true
        scope.launch {
            val out = File(ctx.cacheDir, "vs_preview_${voice.id}.wav")
            val res = VoiceStudio.synthesizeToWav(ctx, text, voice.id, speed, out)
            generating = false
            res.onSuccess { wav -> playWav(wav, tag) }
                .onFailure { e -> AyxToast.show(ctx, e.message ?: Lang.t("Voice generation failed"), Toast.LENGTH_SHORT) }
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Spacer(Modifier.height(topInset + 8.dp))

        // Studio header + single shared Global Voice Pack download card
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    Box(
                        Modifier
                            .size(52.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Brush.linearGradient(listOf(Color(0xFF4DD0C4), Color(0xFF6B8BFF)))),
                        contentAlignment = Alignment.Center,
                    ) {
                        AyxIcon(Icons.Filled.GraphicEq, null, tint = Color.Black, modifier = Modifier.size(28.dp))
                    }
                    Column(Modifier.weight(1f)) {
                        Text(Lang.t("Voice Studio"), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                        Text(
                            Lang.t("Global neural voices (English, Hinglish, Hindi & more). Download once directly to your phone — zero API key."),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (downloading) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            progress = { dlProgress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(CircleShape),
                        )
                        Text(
                            dlStatus.ifBlank { Lang.t("Downloading…") },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else if (!packInstalled) {
                    Button(
                        onClick = {
                            scope.launch {
                                val res = VoiceStudio.downloadPack(ctx)
                                res.onSuccess {
                                    AyxToast.show(ctx, Lang.t("Global voice pack ready!"), Toast.LENGTH_SHORT)
                                }.onFailure { e ->
                                    AyxToast.show(ctx, e.message ?: Lang.t("Download failed"), Toast.LENGTH_LONG)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                    ) {
                        AyxIcon(Icons.Filled.Download, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(Lang.t("Download Global Voice Pack (~126 MB)"))
                    }
                } else {
                    Row(
                        Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            Lang.t("Installed on device") + " · " + VoiceStudio.installedSizeMb(ctx),
                            style = MaterialTheme.typography.labelMedium,
                            color = Color(0xFF4DD07A),
                            fontWeight = FontWeight.SemiBold,
                        )
                        IconButton(onClick = { stopAudio(); confirmDelete = true }) {
                            AyxIcon(Icons.Filled.Delete, "Delete pack", tint = VS_RED, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            }
        }

        // Exactly 2 soft real-human voices (Female: Heart & Male: Michael)
        VoiceStudio.VOICES.forEach { voice ->
            val isSelected = selectedId == voice.id
            val isPlaying = playingId == voice.id
            val accent = if (voice.gender == "Female") Color(0xFFFF7EB6) else Color(0xFF82AAFF)

            Surface(
                shape = RoundedCornerShape(24.dp),
                color = if (isSelected) MaterialTheme.colorScheme.surfaceContainerHigh else MaterialTheme.colorScheme.surfaceContainer,
                border = if (isSelected) BorderStroke(1.5.dp, accent.copy(alpha = 0.72f)) else BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(24.dp))
                    .clickable { VoiceStudio.selectVoice(voice.id) },
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Box(
                            Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(accent.copy(alpha = 0.18f))
                                .border(1.dp, accent.copy(alpha = 0.45f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(voice.badge, color = accent, fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
                        }
                        Column(Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(voice.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Surface(shape = RoundedCornerShape(999.dp), color = accent.copy(alpha = 0.16f)) {
                                    Text(
                                        voice.gender,
                                        color = accent,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                    )
                                }
                            }
                            Text(
                                voice.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (isSelected) {
                            Box(
                                Modifier.size(28.dp).clip(CircleShape).background(accent),
                                contentAlignment = Alignment.Center,
                            ) {
                                AyxIcon(Icons.Filled.Check, "Selected", tint = Color.Black, modifier = Modifier.size(16.dp))
                            }
                        }
                    }

                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        FilledTonalButton(
                            onClick = { speak(voice, voice.sampleText, voice.id) },
                            enabled = !generating || isPlaying,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            if (generating && !isPlaying && isSelected) {
                                CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                            } else {
                                AyxIcon(if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp))
                            }
                            Spacer(Modifier.width(6.dp))
                            Text(if (isPlaying) Lang.t("Stop") else Lang.t("Sample"))
                        }
                        if (!isSelected) {
                            FilledTonalButton(
                                onClick = { VoiceStudio.selectVoice(voice.id) },
                                shape = RoundedCornerShape(14.dp),
                            ) {
                                Text(Lang.t("Use"))
                            }
                        }
                    }
                }
            }
        }

        // Speed + custom global text preview studio
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text(Lang.t("Speaking speed"), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                    Text("%.2fx".format(speed), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                }
                Slider(value = speed, onValueChange = { VoiceStudio.setSpeed(it) }, valueRange = 0.75f..1.35f)
                OutlinedTextField(
                    value = previewText,
                    onValueChange = { previewText = it },
                    label = { Text(Lang.t("Test any text (any language)")) },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 4,
                )
                val activeVoice = VoiceStudio.selectedVoice()
                Button(
                    onClick = { speak(activeVoice, previewText, "custom_preview") },
                    enabled = !generating || playingId == "custom_preview",
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (generating && playingId != "custom_preview") {
                        CircularProgressIndicator(strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(Lang.t("Generating…"))
                    } else {
                        AyxIcon(if (playingId == "custom_preview") Icons.Filled.Stop else Icons.Filled.PlayArrow, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (playingId == "custom_preview") Lang.t("Stop preview")
                            else Lang.t("Speak with") + " ${activeVoice.name}"
                        )
                    }
                }
                Text(
                    Lang.t("Tip: Type .vv <text> in any chat to send a voice note in any language."),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }

    if (confirmDelete) {
        AlertDialog(
            tonalElevation = 0.dp,
            onDismissRequest = { confirmDelete = false },
            containerColor = dialogBg(),
            title = { Text(Lang.t("Delete Global Voice Pack?")) },
            text = { Text(Lang.t("Frees up downloaded model storage on your device. You can download it again anytime.")) },
            confirmButton = {
                TextButton(onClick = {
                    VoiceStudio.deletePack(ctx)
                    confirmDelete = false
                    AyxToast.show(ctx, Lang.t("Voice pack removed"), Toast.LENGTH_SHORT)
                }) { Text(Lang.t("Delete"), color = VS_RED) }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(Lang.t("Cancel")) }
            },
        )
    }
}
