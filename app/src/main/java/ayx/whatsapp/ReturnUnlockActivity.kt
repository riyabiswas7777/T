package ayx.whatsapp

import android.app.Activity
import android.content.res.Configuration
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.addCallback
import androidx.activity.compose.setContent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.toArgb
import androidx.core.view.WindowCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle

/** Covers an existing task while preserving its open chat, draft and pending activity results. */
class ReturnUnlockActivity : FragmentActivity() {
    private var generation by mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        ensureWhatsAyxThemeStores(applicationContext)
        val sysDark = (resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) == Configuration.UI_MODE_NIGHT_YES
        val (theme, dark) = resolveWhatsAyxThemeMode(sysDark)
        val accent = if (ThemeStore.accent.value == "palette") LookFeelStore.palettePrimary(dark) else ThemeStore.accentColor()
        val initialBg = lookFeelScheme(
            theme = theme,
            palette = LookFeelStore.currentPalette(),
            materialYou = LookFeelStore.materialYou.value,
            accent = accent,
            ctx = applicationContext,
            dark = dark,
        ).background.toArgb()
        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.setBackgroundDrawable(ColorDrawable(initialBg))
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= 29) {
            window.isStatusBarContrastEnforced = false
            window.isNavigationBarContrastEnforced = false
        }
        WindowCompat.getInsetsController(window, window.decorView).apply {
            isAppearanceLightStatusBars = !dark
            isAppearanceLightNavigationBars = !dark
        }
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onBackPressedDispatcher.addCallback(this) { moveTaskToBack(true) }
        setContent {
            val epoch = generation
            key(epoch) {
                WhatsAyxTheme {
                    ProtectionGate(this, true) {
                        if (epoch == generation && lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) {
                            setResult(Activity.RESULT_OK)
                            finish()
                            @Suppress("DEPRECATION")
                            overridePendingTransition(0, android.R.anim.fade_out)
                        }
                    }
                }
            }
        }
    }

    override fun onStop() {
        generation++
        super.onStop()
    }
}
