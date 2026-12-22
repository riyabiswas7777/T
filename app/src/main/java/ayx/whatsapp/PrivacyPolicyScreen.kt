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
import androidx.compose.runtime.remember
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
                        Text(Lang.t("Privacy Policy"), modifier = Modifier.semantics { heading() },
                            style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Text(Lang.t("Your data never leaves your device"),
                            style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                    }
                }
                StyledSurface(modifier = Modifier.fillMaxWidth(), shape = uiShapeFor(20), color = colors.surfaceContainerLow) {
                    PrivacyPolicyBody(Modifier.fillMaxWidth().padding(20.dp))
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
                Text(Lang.t("I Agree & Continue"), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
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
