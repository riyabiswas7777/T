package ayx.whatsapp

import android.content.Context
import android.content.ContextWrapper
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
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
    val scope = rememberCoroutineScope()
    val biometricAvailable = visible && ProtectionStore.biometrics(ctx) && canUseBiometrics(ctx)
    val prompt = remember(activity) {
        BiometricPrompt(activity, ContextCompat.getMainExecutor(activity),
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) { unlock() }
                override fun onAuthenticationError(code: Int, message: CharSequence) {
                    if (code != BiometricPrompt.ERROR_CANCELED && code != BiometricPrompt.ERROR_NEGATIVE_BUTTON &&
                        code != BiometricPrompt.ERROR_USER_CANCELED) error = message.toString()
                }
            })
    }
    DisposableEffect(prompt) { onDispose { prompt.cancelAuthentication() } }
    val promptInfo = remember {
        BiometricPrompt.PromptInfo.Builder().setTitle("Unlock WhatsAyX")
            .setAllowedAuthenticators(biometricTypes).setNegativeButtonText("Use app passcode").build()
    }
    LaunchedEffect(biometricAvailable) {
        if (biometricAvailable) activity.lifecycle.withResumed { prompt.authenticate(promptInfo) }
    }
    Surface(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().systemBarsPadding().imePadding().padding(28.dp),
            verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text("Unlock WhatsAyX", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(20.dp))
            PinField("App passcode", pin) { pin = it; error = "" }
            if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            Spacer(Modifier.height(12.dp))
            Button(enabled = visible && ProtectionStore.valid(pin) && !busy, onClick = {
                busy = true
                val entered = pin
                scope.launch {
                    try {
                        withContext(Dispatchers.IO) { ProtectionStore.verify(ctx, entered) }
                        unlock()
                    } catch (e: CancellationException) { throw e }
                    catch (e: Exception) { error = pinMessage(e); pin = "" }
                    finally { busy = false }
                }
            }) { Text("Unlock") }
            if (biometricAvailable) TextButton(onClick = { prompt.authenticate(promptInfo) }) {
                Text("Use fingerprint or face")
            }
        }
    }
}

private fun pinMessage(e: Exception) =
    if (e is ProtectionStore.PinError) e.message.orEmpty() else "Couldn’t access secure storage. Try again."

@Composable
private fun PinField(label: String, value: String, change: (String) -> Unit) {
    OutlinedTextField(value, onValueChange = { if (it.length <= 6 && it.all { c -> c in '0'..'9' }) change(it) },
        label = { Text(label) }, singleLine = true, visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        modifier = Modifier.fillMaxWidth())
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
    SettingsGroup("App lock") {
        Text(if (enabled) "WhatsAyX locks when you leave the app." else "Require a passcode when you open WhatsAyX.",
            Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
        if (enabled) {
            TextButton(onClick = { action = PinAction.CHANGE }) { Text("Change passcode") }
            val available = canUseBiometrics(context)
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Fingerprint or face unlock")
                    if (!available) Text("Enroll a supported biometric in Android settings.",
                        style = MaterialTheme.typography.bodySmall)
                }
                Switch(checked = biometric, enabled = available || biometric, onCheckedChange = { action = PinAction.BIOMETRICS })
            }
            TextButton(onClick = { action = PinAction.DISABLE }) { Text("Turn off protection") }
        } else Button(onClick = { action = PinAction.ENABLE }, modifier = Modifier.padding(12.dp)) { Text("Set app passcode") }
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
        AlertDialog(onDismissRequest = { if (!busy) action = null }, title = { Text(title) }, text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (operation != PinAction.ENABLE) PinField("Current passcode", current) { current = it; error = "" }
                if (needsNew) {
                    PinField("New 6-digit passcode", next) { next = it; error = "" }
                    PinField("Confirm passcode", confirm) { confirm = it; error = "" }
                }
                if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        }, confirmButton = {
            TextButton(enabled = !busy && (operation == PinAction.ENABLE || ProtectionStore.valid(current)) &&
                (!needsNew || (ProtectionStore.valid(next) && ProtectionStore.valid(confirm))), onClick = {
                if (needsNew && next != confirm) { error = "Passcodes don’t match"; return@TextButton }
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
            }) { Text("Confirm") }
        }, dismissButton = { TextButton(enabled = !busy, onClick = { action = null }) { Text("Cancel") } },
            properties = androidx.compose.ui.window.DialogProperties(
                securePolicy = androidx.compose.ui.window.SecureFlagPolicy.SecureOn))
    }
}
