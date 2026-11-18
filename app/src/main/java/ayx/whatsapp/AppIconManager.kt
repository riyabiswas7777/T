package ayx.whatsapp

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/**
 * App icon picker (Settings → Appearance → App Icon).
 *
 * The launcher icon is one of 7 components: MainActivity itself (the
 * Default icon) or one of the 6 <activity-alias> entries in the manifest.
 * Exactly one component is enabled at a time; the rest are disabled via
 * PackageManager.setComponentEnabledSetting(DONT_KILL_APP), so the icon
 * changes without killing or restarting the app. The choice persists in
 * SharedPreferences ("ayx_prefs", key "app_icon") across restarts.
 */
data class AppIcon(
    val id: String,
    val name: String,
    val mipmapRes: Int,
    val previewRes: Int,
    /** Fully-qualified alias class name, or null for the Default icon (MainActivity). */
    val aliasClassName: String?,
)

object AppIconManager {
    const val PREFS_NAME = "ayx_prefs"
    const val PREF_KEY = "app_icon"
    const val DEFAULT_ID = "default"

    val ICONS: List<AppIcon> = listOf(
        AppIcon(
            id = DEFAULT_ID,
            name = "Default",
            mipmapRes = R.mipmap.ic_launcher,
            // v300 fix: R.mipmap.ic_launcher is an <adaptive-icon> XML
            // (mipmap-anydpi-v26), NOT a raster image — Compose
            // painterResource() throws IllegalArgumentException on it
            // ("Only VectorDrawables and rasterized asset types are
            // supported"). The adaptive icon's foreground IS a raster
            // PNG (ic_launcher_teal), so use that as the preview.
            previewRes = R.drawable.ic_launcher_teal,
            aliasClassName = null,
        ),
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
            id = "ax_peri",
            name = "AX Periwinkle",
            mipmapRes = R.mipmap.ic_launcher_ax_peri,
            previewRes = R.drawable.ic_preview_ax_peri,
            aliasClassName = "ayx.whatsapp.IconAxPeri",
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

    /**
     * Switches the launcher icon. Runs on a background thread and never
     * kills the app (DONT_KILL_APP) — the launcher picks up the new icon
     * on its own. The choice is saved before the toggle so a restart
     * always restores the same icon.
     */
    fun setIcon(context: Context, id: String) {
        val icon = iconById(id)
        val appContext = context.applicationContext
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putString(PREF_KEY, icon.id).apply()
        Thread {
            try {
                val pm = appContext.packageManager
                for (candidate in ICONS) {
                    val className = candidate.aliasClassName ?: "ayx.whatsapp.MainActivity"
                    val state = if (candidate.id == icon.id) {
                        PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                    } else {
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED
                    }
                    pm.setComponentEnabledSetting(
                        ComponentName(appContext.packageName, className),
                        state,
                        PackageManager.DONT_KILL_APP,
                    )
                }
            } catch (_: Exception) {
                // Icon toggle is best-effort (some launchers/OEMs ignore it);
                // the saved preference still restores the choice on restart.
            }
        }.start()
    }
}
