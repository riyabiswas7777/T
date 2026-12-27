package ayx.whatsapp

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Default iOS-style WHITE pill toast that works even OUTSIDE the app when
 * "Display over other apps" (SYSTEM_ALERT_WINDOW) is granted. Gracefully
 * falls back to standard Android heads-up notification / toast otherwise.
 */
object AyxOverlayToast {
    private const val PREF = "ayx_overlay_toast"
    private const val KEY_ENABLED = "enabled"

    private val handler = Handler(Looper.getMainLooper())
    private var activeView: View? = null
    private var activeWm: WindowManager? = null
    private val dismissRunnable = Runnable { dismiss() }

    fun isEnabled(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean(KEY_ENABLED, true)

    fun setEnabled(ctx: Context, on: Boolean) {
        ctx.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putBoolean(KEY_ENABLED, on).apply()
    }

    fun hasPermission(ctx: Context): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) Settings.canDrawOverlays(ctx) else true

    fun dismiss() {
        val v = activeView ?: return
        val wm = activeWm
        activeView = null
        activeWm = null
        runCatching { wm?.removeViewImmediate(v) }
    }

    fun show(
        ctx: Context,
        title: String,
        body: String,
        dp: Bitmap? = null,
        openChatJid: String? = null,
        accountId: String = "1",
        durationMs: Long = 3200L,
    ) {
        if (!isEnabled(ctx) || !hasPermission(ctx)) return
        val appCtx = ctx.applicationContext
        handler.post {
            runCatching {
                dismiss()
                val wm = appCtx.getSystemService(Context.WINDOW_SERVICE) as? WindowManager ?: return@post
                val density = appCtx.resources.displayMetrics.density
                fun dpx(dpVal: Float) = (dpVal * density).toInt()

                val pill = LinearLayout(appCtx).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dpx(10f), dpx(8f), dpx(16f), dpx(8f))
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = 24f * density
                        setColor(AndroidColor.parseColor("#EB1E1F22"))
                        setStroke(dpx(0.8f).coerceAtLeast(1), AndroidColor.parseColor("#2BFFFFFF"))
                    }
                    elevation = 10f * density
                }

                // Compact Image-5 style pill: circular sender DP or app icon on the left.
                val iconBmp: Bitmap? = dp ?: runCatching {
                    val iconId = appCtx.applicationInfo.icon
                    if (iconId != 0) android.graphics.BitmapFactory.decodeResource(appCtx.resources, iconId) else null
                }.getOrNull()
                if (iconBmp != null) {
                    val iv = ImageView(appCtx).apply {
                        layoutParams = LinearLayout.LayoutParams(dpx(24f), dpx(24f)).apply {
                            rightMargin = dpx(9f)
                        }
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        setImageBitmap(iconBmp)
                        outlineProvider = object : android.view.ViewOutlineProvider() {
                            override fun getOutline(view: View, outline: android.graphics.Outline) {
                                outline.setOval(0, 0, view.width, view.height)
                            }
                        }
                        clipToOutline = true
                    }
                    pill.addView(iv)
                }

                val labelText = when {
                    title.isNotBlank() && title != "WhatsAyX" && body.isNotBlank() -> "$title $body"
                    body.isNotBlank() -> body
                    else -> title.ifBlank { "WhatsAyX" }
                }
                val maxTextW = (appCtx.resources.displayMetrics.widthPixels - dpx(108f)).coerceAtLeast(dpx(140f))
                pill.addView(TextView(appCtx).apply {
                    text = labelText
                    setTextColor(AndroidColor.WHITE)
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                    typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
                    maxLines = 1
                    maxWidth = maxTextW
                    ellipsize = TextUtils.TruncateAt.END
                })

                if (openChatJid != null) {
                    pill.setOnClickListener {
                        dismiss()
                        runCatching {
                            val intent = Intent(appCtx, MainActivity::class.java)
                                .putExtra("openChat", openChatJid)
                                .putExtra(NotificationHelper.EXTRA_OPEN_ACCOUNT, accountId)
                                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
                            appCtx.startActivity(intent)
                        }
                    }
                } else {
                    pill.setOnClickListener { dismiss() }
                }

                val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O)
                    WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE

                val params = WindowManager.LayoutParams(
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT,
                ).apply {
                    gravity = Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
                    y = dpx(74f)
                }

                pill.alpha = 0f
                pill.translationY = dpx(16f).toFloat()
                pill.scaleX = 0.94f
                pill.scaleY = 0.94f
                wm.addView(pill, params)
                activeView = pill
                activeWm = wm
                pill.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f).setDuration(190L).start()

                handler.removeCallbacks(dismissRunnable)
                handler.postDelayed(dismissRunnable, durationMs)
            }
        }
    }
}
