package ayx.whatsapp

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

data class AppIcon(
    val id: String,
    val name: String,
    val mipmapRes: Int,
    val previewRes: Int,
    val aliasClassName: String,
    val splashTheme: Int,
)

object AppIconManager {
    const val PREFS_NAME = "ayx_prefs"
    const val PREF_KEY = "app_icon"
    const val DEFAULT_ID = "ax_aurora"

    val ICONS: List<AppIcon> = listOf(
        AppIcon(
            id = "ax_aurora",
            name = "AX Aurora",
            mipmapRes = R.mipmap.ic_launcher_ax_aurora,
            previewRes = R.drawable.ic_preview_ax_aurora,
            aliasClassName = "ayx.whatsapp.IconAxAurora",
            splashTheme = R.style.SplashIconAxAurora,
        ),
        AppIcon(
            id = "ayx_aurora",
            name = "AyX Aurora",
            mipmapRes = R.mipmap.ic_launcher_ayx_aurora,
            previewRes = R.drawable.ic_preview_ayx_aurora,
            aliasClassName = "ayx.whatsapp.IconAyxAurora",
            splashTheme = R.style.SplashIconAyxAurora,
        ),
        AppIcon(
            id = "ayx_green",
            name = "AyX Green Glow",
            mipmapRes = R.mipmap.ic_launcher_ayx_green,
            previewRes = R.drawable.ic_preview_ayx_green,
            aliasClassName = "ayx.whatsapp.IconAyxGreen",
            splashTheme = R.style.SplashIconAyxGreen,
        ),
        AppIcon(
            id = "ax_peri",
            name = "AX Periwinkle",
            mipmapRes = R.mipmap.ic_launcher_ax_peri,
            previewRes = R.drawable.ic_preview_ax_peri,
            aliasClassName = "ayx.whatsapp.IconAxPeri",
            splashTheme = R.style.SplashIconAxPeri,
        ),
        AppIcon(
            id = "ayx_peri",
            name = "AyX Periwinkle",
            mipmapRes = R.mipmap.ic_launcher_ayx_peri,
            previewRes = R.drawable.ic_preview_ayx_peri,
            aliasClassName = "ayx.whatsapp.IconAyxPeri",
            splashTheme = R.style.SplashIconAyxPeri,
        ),
        AppIcon(
            id = "ax_green",
            name = "AX Green Glow",
            mipmapRes = R.mipmap.ic_launcher_ax_green,
            previewRes = R.drawable.ic_preview_ax_green,
            aliasClassName = "ayx.whatsapp.IconAxGreen",
            splashTheme = R.style.SplashIconAxGreen,
        ),
    )

    fun iconById(id: String): AppIcon =
        ICONS.firstOrNull { it.id == id } ?: ICONS.first()

    fun getCurrentIcon(context: Context): AppIcon {
        val id = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(PREF_KEY, DEFAULT_ID) ?: DEFAULT_ID
        return iconById(id)
    }

    @Synchronized
    fun setIcon(context: Context, id: String) {
        val chosen = iconById(id)
        val pm = context.packageManager
        fun setComponent(name: String, state: Int) {
            val component = ComponentName(context.packageName, name)
            if (pm.getComponentEnabledSetting(component) != state)
                pm.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
        }
        setComponent(chosen.aliasClassName, PackageManager.COMPONENT_ENABLED_STATE_ENABLED)
        // Older releases disabled the deep-link / notification activity along with the launcher.
        setComponent(MainActivity::class.java.name, PackageManager.COMPONENT_ENABLED_STATE_DEFAULT)
        for (other in ICONS) if (other != chosen)
            setComponent(other.aliasClassName, PackageManager.COMPONENT_ENABLED_STATE_DISABLED)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(PREF_KEY, chosen.id).apply()
        if (android.os.Build.VERSION.SDK_INT >= 31 && context is android.app.Activity)
            context.splashScreen.setSplashScreenTheme(chosen.splashTheme)
    }
}

// Each launcher entry declares its icon and native cold-start theme before app code runs.
class IconAxAurora : MainActivity()
class IconAyxAurora : MainActivity()
class IconAyxGreen : MainActivity()
class IconAxPeri : MainActivity()
class IconAyxPeri : MainActivity()
class IconAxGreen : MainActivity()
