package ayx.whatsapp

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

@Composable
fun PrivacyGate(onAgree: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val ctx = LocalContext.current
    // Live backend links on first start; empty = button gone.
    var links by remember { mutableStateOf<AyxSync.LinksConfig?>(null) }
    LaunchedEffect(Unit) {
        // Pre-warm the local gateway while the policy is on screen:
        // GatewayApp (which normally starts node) is not composed until
        // Agree, so extraction + node boot all landed AFTER the tap and
        // the user sat on "Connecting… / gateway isn't responding" for
        // 20s+. Node is on-device only; starting it here changes no data
        // flow, it just removes the dead wait after Agree.
        kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.IO) {
            runCatching { NodeRuntime.ensureStarted(ctx.applicationContext) }
        }
        AyxSync.refreshConfigAsync(ctx)
        // Poll briefly for the fresh config to land.
        repeat(20) {
            val cfg = AyxSync.appConfig(ctx)
            if (cfg != null) { links = cfg.links; return@LaunchedEffect }
            kotlinx.coroutines.delay(500)
        }
    }
    fun openLink(url: String) {
        if (url.isBlank()) return
        runCatching {
            ctx.startActivity(android.content.Intent(android.content.Intent.ACTION_VIEW, android.net.Uri.parse(url)))
        }
    }
    Box(Modifier.fillMaxSize().safeDrawingPadding(), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 600.dp).fillMaxSize()) {
            Column(
                Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp, vertical = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp),
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(48.dp).background(colors.primaryContainer, uiShapeFor(16)),
                        contentAlignment = Alignment.Center,
                    ) {
                        AyxIcon(Icons.Filled.Shield, null, tint = colors.onPrimaryContainer, modifier = Modifier.size(26.dp))
                    }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Privacy Policy", modifier = Modifier.semantics { heading() },
                            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text("Your data never leaves your device",
                            style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    }
                }
                StyledSurface(modifier = Modifier.fillMaxWidth(), shape = uiShapeFor(20), color = colors.surfaceContainerLow) {
                    PrivacyPolicyBody(Modifier.fillMaxWidth().padding(20.dp))
                }
                val ig = links?.instagram ?: ""
                val tg = links?.telegram ?: ""
                val web = links?.website ?: ""
                val priv = links?.privacyPolicy ?: ""
                // Always shown: the official WhatsApp Web linked-device
                // page this app's connection is based on.
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = { openLink("https://web.whatsapp.com") }, shape = uiShapeFor(14)) { Text("web.whatsapp.com") }
                }
                if (ig.isNotEmpty() || tg.isNotEmpty() || web.isNotEmpty() || priv.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (ig.isNotEmpty()) Button(onClick = { openLink(ig) }, shape = uiShapeFor(14)) { Text("Instagram") }
                        if (tg.isNotEmpty()) Button(onClick = { openLink(tg) }, shape = uiShapeFor(14)) { Text("Telegram") }
                        if (web.isNotEmpty()) Button(onClick = { openLink(web) }, shape = uiShapeFor(14)) { Text("Website") }
                        if (priv.isNotEmpty()) Button(onClick = { openLink(priv) }, shape = uiShapeFor(14)) { Text("Privacy Policy") }
                    }
                }
            }
            HorizontalDivider(color = colors.outlineVariant)
            Button(
                onClick = onAgree,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp).fillMaxWidth().heightIn(min = 52.dp),
                shape = uiShapeFor(14),
            ) {
                AyxIcon(Icons.Filled.CheckCircle, null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(8.dp))
                Text("I Agree & Continue", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
            }
        }
    }
}

private val numberedPolicySection = Regex("""^(\d+\. [^.]+\.)\s+(.+)$""", RegexOption.DOT_MATCHES_ALL)

@Composable
internal fun PrivacyPolicyBody(modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val paragraphs = remember(ctx) { AyxPrivacy.text(ctx).split("\n\n") }
    Column(modifier, verticalArrangement = Arrangement.spacedBy(18.dp)) {
        for (paragraph in paragraphs) {
            val section = numberedPolicySection.matchEntire(paragraph)
            if (section == null) {
                Text(paragraph, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface)
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(section.groupValues[1], modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text(section.groupValues[2], style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}
