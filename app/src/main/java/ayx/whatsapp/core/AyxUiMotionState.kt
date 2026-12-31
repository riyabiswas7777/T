package ayx.whatsapp.core

import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf

/**
 * Shared pure UI motion toggle state hosted in `ayx.whatsapp.core` so `ayx.whatsapp.ui`
 * depends only on `core` (breaking the `ayx/whatsapp <-> ayx/whatsapp/ui` directory cycle).
 * `LookFeelStore.disableAnimations` delegates directly to this single instance.
 */
object AyxUiMotionState {
    val disableAnimations = mutableStateOf(false)

    /**
     * Press feedback mirrored from the selected Animation Style
     * (ui.AyxPressIndication.ayxSyncPressStyle, called by the theme).
     * Defaults = classic 0.97 / 120ms press, so behaviour is unchanged
     * until a style syncs. NONE style sets pressEnabled=false.
     */
    val pressEnabled = mutableStateOf(true)
    val pressScale = mutableFloatStateOf(0.97f)
    val pressAlpha = mutableFloatStateOf(1f)
    val pressMs = mutableIntStateOf(120)
}
