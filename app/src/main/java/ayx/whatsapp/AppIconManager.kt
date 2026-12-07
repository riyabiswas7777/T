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
        ),
        AppIcon(
            id = "ayx_aurora",
            name = "AyX Aurora",
            mipmapRes = R.mipmap.ic_launcher_ayx_aurora,
            previewRes = R.drawable.ic_preview_ayx_aurora,
            aliasClassName = "ayx.whatsapp.IconAyxAurora",
        ),
        AppIcon(
            id = "ayx_green",
            name = "AyX Green Glow",
            mipmapRes = R.mipmap.ic_launcher_ayx_green,
            previewRes = R.drawable.ic_preview_ayx_green,
            aliasClassName = "ayx.whatsapp.IconAyxGreen",
        ),
        AppIcon(
            id = "ayx_peri",
            name = "AyX Periwinkle",
            mipmapRes = R.mipmap.ic_launcher_ayx_peri,
            previewRes = R.drawable.ic_preview_ayx_peri,
            aliasClassName = "ayx.whatsapp.IconAyxPeri",
        ),
        AppIcon(
            id = "ax_green",
            name = "AX Green Glow",
            mipmapRes = R.mipmap.ic_launcher_ax_green,
            previewRes = R.drawable.ic_preview_ax_green,
            aliasClassName = "ayx.whatsapp.IconAxGreen",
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
    }
}

// Each launcher entry declares its own home-screen icon.
class IconAxAurora : MainActivity()
class IconAyxAurora : MainActivity()
class IconAyxGreen : MainActivity()
class IconAyxPeri : MainActivity()
class IconAxGreen : MainActivity()
