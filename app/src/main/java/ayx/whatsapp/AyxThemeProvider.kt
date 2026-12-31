package ayx.whatsapp

import android.app.Activity
import android.content.Context
import android.graphics.drawable.ColorDrawable
import android.hardware.display.DisplayManager
import android.os.Build
import android.view.Display
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import ayx.whatsapp.ui.AyxPressIndication
import ayx.whatsapp.ui.UiAnimationSettings
import ayx.whatsapp.ui.ayxSyncPressStyle
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Provides the active [AyxTheme] to the composition.
 * Screens read [AyxThemeProvider.current] instead of hardcoded colors.
 */
val LocalAyxTheme = compositionLocalOf<AyxTheme> { NeumorphismTheme }

object AyxThemeProvider {
    val current: AyxTheme
        @Composable
        @ReadOnlyComposable
        get() = LocalAyxTheme.current
}

/**
 * Observes [ThemeStore.appearanceStyle] and resolves the active theme.
 * Call once near the top of the composition (e.g. inside setContent).
 */
@Composable
fun rememberAyxTheme(): AyxTheme {
    // reading .value makes this recompose on style change
    val styleId = UiStyleStore.uiStyle.value
    return ayxThemeById(styleId)
}

/** Resolves the active theme key (`light`, `dusk`, `dark`, `oled`) and whether it is a dark surface mode. */
internal fun resolveWhatsAyxThemeMode(systemDark: Boolean): Pair<String, Boolean> {
    val mode = ThemeStore.mode.value
    val theme = when (mode) {
        "light", "dusk", "dark", "oled" -> mode
        else -> if (systemDark) "dark" else "light"
    }
    return theme to (theme != "light")
}

/** Ensures all visual/theme preference stores are populated before rendering an Activity window. */
internal fun ensureWhatsAyxThemeStores(context: Context) {
    val appCtx = context.applicationContext
    ThemeStore.init(appCtx)
    LookFeelStore.init(appCtx)
    FontStore.init(appCtx)
    UiStyleStore.init(appCtx)
    IconStyleSettings.init(appCtx)
    AyxCustomThemeStore.init(appCtx)
}

/**
 * Shared root theme wrapper used by MainActivity and ReturnUnlockActivity so the lock screen
 * inherits WhatsAyX's exact dark/OLED/dusk/light palette, typography, shapes, and transparent system bars.
 */
@Composable
fun WhatsAyxTheme(content: @Composable () -> Unit) {
    val sysDark = isSystemInDarkTheme()
    val (theme, dark) = resolveWhatsAyxThemeMode(sysDark)
    val appCtx = LocalContext.current
    val palette = LookFeelStore.currentPalette()
    val accent = if (ThemeStore.accent.value == "palette") {
        LookFeelStore.palettePrimary(dark)
    } else {
        ThemeStore.accentColor()
    }
    val materialYou = LookFeelStore.materialYou.value
    val customOn = AyxCustomThemeStore.enabled.value
    val customSig = "${AyxCustomThemeStore.headerColor.intValue}|${AyxCustomThemeStore.navBarColor.intValue}|${AyxCustomThemeStore.settingsUiColor.intValue}|${AyxCustomThemeStore.backgroundColor.intValue}|${AyxCustomThemeStore.accentColor.intValue}|${AyxCustomThemeStore.textColor.intValue}"
    val baseScheme = remember(theme, palette.id, materialYou, accent, dark) {
        lookFeelScheme(
            theme = theme,
            palette = palette,
            materialYou = materialYou,
            accent = accent,
            ctx = appCtx,
            dark = dark,
        )
    }
    val scheme = remember(baseScheme, customOn, customSig) {
        AyxCustomThemeStore.applyToScheme(baseScheme)
    }
    val resolvedDark = scheme.background.luminance() < 0.5f
    val perfHigh = LookFeelStore.resolvedPerf(appCtx) != "lite" || LookFeelStore.smoothMotion.value
    val appFam = FontStore.appFamily(appCtx)
    val appTypo = remember(appFam) { FontStore.typographyFor(appFam) }
    // Selected Animation Style drives EVERYTHING smooth: screen
    // transition + back (AyxAnimatedScreen) and now button/row press
    // too — global press indication instead of per-button ripple, and
    // the style mirrored for ayxPress/FABs. Style change in Settings
    // recomposes here, so press updates live with the transition.
    val animStyle = UiAnimationSettings.animationStyle.value
    SideEffect { ayxSyncPressStyle(animStyle) }
    CompositionLocalProvider(
        LocalUiStyle provides rememberUiStyle(),
        LocalAyxTheme provides rememberAyxTheme(),
        LocalIndication provides AyxPressIndication,
    ) {
        MaterialTheme(colorScheme = scheme, typography = appTypo, shapes = rememberUiShapes()) {
            val view = LocalView.current
            val windowBgArgb = MaterialTheme.colorScheme.background.toArgb()
            LaunchedEffect(view, resolvedDark, windowBgArgb, perfHigh) {
                val activity = view.context as? Activity ?: return@LaunchedEffect
                val window = activity.window
                WindowCompat.setDecorFitsSystemWindows(window, false)
                window.setBackgroundDrawable(ColorDrawable(windowBgArgb))
                window.statusBarColor = android.graphics.Color.TRANSPARENT
                window.navigationBarColor = android.graphics.Color.TRANSPARENT
                if (Build.VERSION.SDK_INT >= 29) {
                    window.isStatusBarContrastEnforced = false
                    window.isNavigationBarContrastEnforced = false
                }
                WindowCompat.getInsetsController(window, view).apply {
                    isAppearanceLightStatusBars = !resolvedDark
                    isAppearanceLightNavigationBars = !resolvedDark
                }
                try {
                    val attrs = window.attributes
                    val targetHz = if (perfHigh) {
                        val dm = view.context.getSystemService(Context.DISPLAY_SERVICE) as? DisplayManager
                        dm?.getDisplay(Display.DEFAULT_DISPLAY)?.supportedModes?.maxOfOrNull { it.refreshRate } ?: 0f
                    } else 0f
                    if (attrs.preferredRefreshRate != targetHz) {
                        attrs.preferredRefreshRate = targetHz
                        window.attributes = attrs
                    }
                } catch (_: Exception) { }
            }
            content()
        }
    }
}
