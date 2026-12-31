package ayx.whatsapp.core

import androidx.compose.runtime.mutableStateOf

/**
 * Shared pure UI motion toggle state hosted in `ayx.whatsapp.core` so `ayx.whatsapp.ui`
 * depends only on `core` (breaking the `ayx/whatsapp <-> ayx/whatsapp/ui` directory cycle).
 * `LookFeelStore.disableAnimations` delegates directly to this single instance.
 */
object AyxUiMotionState {
    val disableAnimations = mutableStateOf(false)
}
