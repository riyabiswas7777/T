package ayx.whatsapp

import android.content.Context

internal object AyxPrivacy {
    // Renew consent on upgrade because the previous policy claimed all data stayed local.
    private const val KEY = "privacy_agreed_v2"

    fun text(ctx: Context): String =
        ctx.resources.openRawResource(R.raw.privacy_policy).bufferedReader().use { it.readText().trimEnd() }

    fun accepted(ctx: Context): Boolean =
        ctx.getSharedPreferences("wagw", Context.MODE_PRIVATE).getBoolean(KEY, false)

    fun accept(ctx: Context) {
        ctx.getSharedPreferences("wagw", Context.MODE_PRIVATE).edit().putBoolean(KEY, true).apply()
    }
}
