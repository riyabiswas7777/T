package ayx.whatsapp

import ayx.whatsapp.core.ayxShake

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.SecureFlagPolicy
import androidx.core.content.ContextCompat
import androidx.lifecycle.withResumed
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val biometricTypes = BiometricManager.Authenticators.BIOMETRIC_WEAK
private fun canUseBiometrics(ctx: Context) =
    BiometricManager.from(ctx).canAuthenticate(biometricTypes) == BiometricManager.BIOMETRIC_SUCCESS

@Composable
internal fun ProtectionGate(activity: androidx.fragment.app.FragmentActivity, visible: Boolean, onUnlocked: () -> Unit) {
    val unlock by rememberUpdatedState(onUnlocked)
    val ctx = activity.applicationContext
    var pin by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var shakeTick by remember { mutableIntStateOf(0) }
    val shakeX = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val biometricAvailable = visible && ProtectionStore.biometrics(ctx) && canUseBiometrics(ctx)

    LaunchedEffect(shakeTick) {
        if (shakeTick > 0) shakeX.ayxShake()
    }

    val prompt = remember(activity) {
        BiometricPrompt(
            activity,
            ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    unlock()
                }
                override fun onAuthenticationError(code: Int, message: CharSequence) {
                    if (code != BiometricPrompt.ERROR_CANCELED &&
                        code != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        code != BiometricPrompt.ERROR_USER_CANCELED
                    ) {
                        error = message.toString()
                    }
                }
            },
        )
    }
    DisposableEffect(prompt) { onDispose { prompt.cancelAuthentication() } }
    val promptInfo = remember {
        BiometricPrompt.PromptInfo.Builder()
            .setTitle(Lang.t("Unlock WhatsAyX"))
            .setAllowedAuthenticators(biometricTypes)
            .setNegativeButtonText(Lang.t("Use app passcode"))
            .build()
    }
    LaunchedEffect(biometricAvailable) {
        if (biometricAvailable) activity.lifecycle.withResumed { prompt.authenticate(promptInfo) }
    }

    fun submitPin(entered: String) {
        if (!visible || !ProtectionStore.valid(entered) || busy) return
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) { ProtectionStore.verify(ctx, entered) }
                unlock()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = pinMessage(e)
                pin = ""
                shakeTick++
            } finally {
                busy = false
            }
        }
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .imePadding()
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Box(
                Modifier
                    .size(64.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center,
            ) {
                AyxIcon(
                    Icons.Filled.Lock,
                    contentDescription = Lang.t("Locked"),
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(30.dp),
                )
            }
            Spacer(Modifier.height(16.dp))
            Text(
                Lang.t("WhatsAyX Locked"),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onBackground,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                Lang.t("Enter your 6-digit app passcode"),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            Spacer(Modifier.height(24.dp))
            Surface(
                shape = uiShapeFor(24),
                color = dialogBg(),
                tonalElevation = 0.dp,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 420.dp)
                    .graphicsLayer { translationX = shakeX.value * density },
            ) {
                Column(
                    Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        repeat(6) { idx ->
                            val filled = idx < pin.length
                            Box(
                                Modifier
                                    .size(if (filled) 12.dp else 10.dp)
                                    .clip(CircleShape)
                                    .background(
                                        when {
                                            error.isNotBlank() && pin.isEmpty() -> MaterialTheme.colorScheme.error.copy(alpha = 0.65f)
                                            filled -> MaterialTheme.colorScheme.primary
                                            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                                        },
                                    ),
                            )
                        }
                    }
                    Spacer(Modifier.height(18.dp))
                    PinField(
                        label = Lang.t("App passcode"),
                        value = pin,
                        imeAction = ImeAction.Done,
                        onDone = { submitPin(pin) },
                    ) { next ->
                        pin = next
                        error = ""
                        if (ProtectionStore.valid(next) && visible && !busy) {
                            submitPin(next)
                        }
                    }
                    if (error.isNotBlank()) {
                        Spacer(Modifier.height(10.dp))
                        Surface(
                            shape = uiShapeFor(12),
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                error,
                                color = MaterialTheme.colorScheme.error,
                                style = MaterialTheme.typography.bodySmall,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            )
                        }
                    }
                    Spacer(Modifier.height(16.dp))
                    Button(
                        enabled = visible && ProtectionStore.valid(pin) && !busy,
                        onClick = { submitPin(pin) },
                        shape = uiShapeFor(18),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp),
                    ) {
                        if (busy) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Text(Lang.t("Unlock"), fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
            if (biometricAvailable) {
                Spacer(Modifier.height(14.dp))
                OutlinedButton(
                    onClick = { prompt.authenticate(promptInfo) },
                    shape = uiShapeFor(18),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp)
                        .height(48.dp),
                ) {
                    AyxIcon(
                        Icons.Filled.Fingerprint,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(Lang.t("Use fingerprint or face"), color = MaterialTheme.colorScheme.onSurface)
                }
            }
        }
    }
}

private fun pinMessage(e: Exception) =
    if (e is ProtectionStore.PinError) e.message.orEmpty() else "Couldn’t access secure storage. Try again."

@Composable
private fun PinField(
    label: String,
    value: String,
    imeAction: ImeAction = ImeAction.Next,
    onDone: () -> Unit = {},
    change: (String) -> Unit,
) {
    var revealed by remember { mutableStateOf(false) }
    OutlinedTextField(
        value = value,
        onValueChange = { if (it.length <= 6 && it.all { c -> c in '0'..'9' }) change(it) },
        label = { Text(Lang.t(label)) },
        singleLine = true,
        shape = uiShapeFor(16),
        visualTransformation = if (revealed) VisualTransformation.None else PasswordVisualTransformation(),
        trailingIcon = {
            IconButton(onClick = { revealed = !revealed }) {
                AyxIcon(
                    if (revealed) Icons.Filled.VisibilityOff else Icons.Filled.Visibility,
                    contentDescription = if (revealed) Lang.t("Hide passcode") else Lang.t("Show passcode"),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        },
        keyboardOptions = KeyboardOptions(
            keyboardType = KeyboardType.NumberPassword,
            imeAction = imeAction,
        ),
        keyboardActions = KeyboardActions(onDone = { onDone() }),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = MaterialTheme.colorScheme.primary,
            unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
            focusedLabelColor = MaterialTheme.colorScheme.primary,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
}

private enum class PinAction { ENABLE, CHANGE, BIOMETRICS, DISABLE }

@Composable
internal fun ProtectionSettings() {
    val context = LocalContext.current
    val activity = remember(context) {
        generateSequence(context) { (it as? ContextWrapper)?.baseContext }.filterIsInstance<MainActivity>().first()
    }
    var enabled by remember { mutableStateOf(ProtectionStore.enabled(context)) }
    var biometric by remember { mutableStateOf(ProtectionStore.biometrics(context)) }
    var action by remember { mutableStateOf<PinAction?>(null) }
    SettingsGroup(Lang.t("App lock")) {
        Text(
            if (enabled) Lang.t("WhatsAyX locks when you leave the app.") else Lang.t("Require a passcode when you open WhatsAyX."),
            Modifier.padding(16.dp),
            style = MaterialTheme.typography.bodyMedium,
        )
        if (enabled) {
            TextButton(onClick = { action = PinAction.CHANGE }) { Text(Lang.t("Change passcode")) }
            val available = canUseBiometrics(context)
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(Lang.t("Fingerprint or face unlock"))
                    if (!available) Text(Lang.t("Enroll a supported biometric in Android settings."),
                        style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = biometric, enabled = available || biometric, onCheckedChange = { action = PinAction.BIOMETRICS })
            }
            TextButton(onClick = { action = PinAction.DISABLE }) { Text(Lang.t("Turn off protection")) }
        } else {
            Button(
                onClick = { action = PinAction.ENABLE },
                shape = uiShapeFor(16),
                modifier = Modifier.padding(12.dp),
            ) { Text(Lang.t("Set app passcode")) }
        }
    }
    val operation = action ?: return
    key(operation) {
        var current by remember { mutableStateOf("") }
        var next by remember { mutableStateOf("") }
        var confirm by remember { mutableStateOf("") }
        var busy by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf("") }
        val scope = rememberCoroutineScope()
        val needsNew = operation == PinAction.ENABLE || operation == PinAction.CHANGE
        val title = when (operation) {
            PinAction.ENABLE -> "Set app passcode"
            PinAction.CHANGE -> "Change passcode"
            PinAction.DISABLE -> "Turn off protection"
            PinAction.BIOMETRICS -> if (biometric) "Turn off biometric unlock" else "Enable biometric unlock"
        }
        AlertDialog(tonalElevation = 0.dp, 
            onDismissRequest = { if (!busy) action = null },
            shape = RoundedCornerShape(24.dp),
            containerColor = dialogBg(),
            title = { Text(Lang.t(title), fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (operation != PinAction.ENABLE) PinField(Lang.t("Current passcode"), current) { current = it; error = "" }
                    if (needsNew) {
                        PinField(Lang.t("New 6-digit passcode"), next) { next = it; error = "" }
                        PinField(Lang.t("Confirm passcode"), confirm, imeAction = ImeAction.Done) { confirm = it; error = "" }
                    }
                    if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                Button(
                    enabled = !busy && (operation == PinAction.ENABLE || ProtectionStore.valid(current)) &&
                        (!needsNew || (ProtectionStore.valid(next) && ProtectionStore.valid(confirm))),
                    shape = uiShapeFor(16),
                    onClick = {
                        if (needsNew && next != confirm) { error = Lang.t("Passcodes don’t match"); return@Button }
                        busy = true
                        scope.launch {
                            try {
                                withContext(Dispatchers.IO) {
                                    when (operation) {
                                        PinAction.ENABLE, PinAction.CHANGE -> ProtectionStore.setPin(context, current, next)
                                        PinAction.DISABLE -> ProtectionStore.disable(context, current)
                                        PinAction.BIOMETRICS -> ProtectionStore.setBiometrics(context, current, !biometric)
                                    }
                                }
                                enabled = ProtectionStore.enabled(context)
                                biometric = ProtectionStore.biometrics(context)
                                activity.protectionChanged()
                                action = null
                            } catch (e: CancellationException) { throw e }
                            catch (e: Exception) { error = pinMessage(e) }
                            finally { busy = false }
                        }
                    },
                ) { Text(Lang.t("Confirm")) }
            },
            dismissButton = {
                TextButton(enabled = !busy, onClick = { action = null }) { Text(Lang.t("Cancel")) }
            },
            properties = DialogProperties(securePolicy = SecureFlagPolicy.SecureOn),
        )
    }
}
