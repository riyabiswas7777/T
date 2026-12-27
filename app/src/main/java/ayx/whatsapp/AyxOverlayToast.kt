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
                    setPadding(dpx(14f), dpx(10f), dpx(18f), dpx(10f))
                    background = GradientDrawable().apply {
                        shape = GradientDrawable.RECTANGLE
                        cornerRadius = 26f * density
                        setColor(AndroidColor.WHITE)
                        setStroke(dpx(1f).coerceAtLeast(1), AndroidColor.parseColor("#18000000"))
                    }
                    elevation = 14f * density
                }

                if (dp != null) {
                    val iv = ImageView(appCtx).apply {
                        layoutParams = LinearLayout.LayoutParams(dpx(34f), dpx(34f)).apply {
                            rightMargin = dpx(10f)
                        }
                        scaleType = ImageView.ScaleType.CENTER_CROP
                        setImageBitmap(dp)
                        outlineProvider = object : android.view.ViewOutlineProvider() {
                            override fun getOutline(view: View, outline: android.graphics.Outline) {
                                outline.setOval(0, 0, view.width, view.height)
                            }
                        }
                        clipToOutline = true
                    }
                    pill.addView(iv)
                } else {
                    val dot = View(appCtx).apply {
                        layoutParams = LinearLayout.LayoutParams(dpx(10f), dpx(10f)).apply {
                            rightMargin = dpx(10f)
                        }
                        background = GradientDrawable().apply {
                            shape = GradientDrawable.OVAL
                            setColor(AndroidColor.parseColor("#25D366"))
                        }
                    }
                    pill.addView(dot)
                }

                val col = LinearLayout(appCtx).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                }
                if (title.isNotBlank()) {
                    col.addView(TextView(appCtx).apply {
                        text = title
                        setTextColor(AndroidColor.parseColor("#111113"))
                        setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
                        typeface = Typeface.DEFAULT_BOLD
                        maxLines = 1
                        ellipsize = TextUtils.TruncateAt.END
                    })
                }
                col.addView(TextView(appCtx).apply {
                    text = body.ifBlank { "New message" }
                    setTextColor(AndroidColor.parseColor(if (title.isNotBlank()) "#52525B" else "#111113"))
                    setTextSize(TypedValue.COMPLEX_UNIT_SP, if (title.isNotBlank()) 12.5f else 13.5f)
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                })
                pill.addView(col)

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
                    (appCtx.resources.displayMetrics.widthPixels - dpx(32f)).coerceAtMost(dpx(360f)),
                    WindowManager.LayoutParams.WRAP_CONTENT,
                    type,
                    WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                        WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or
                        WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
                    PixelFormat.TRANSLUCENT,
                ).apply {
                    gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
                    y = dpx(44f)
                }

                pill.alpha = 0f
                pill.translationY = -dpx(22f).toFloat()
                wm.addView(pill, params)
                activeView = pill
                activeWm = wm
                pill.animate().alpha(1f).translationY(0f).setDuration(200L).start()

                handler.removeCallbacks(dismissRunnable)
                handler.postDelayed(dismissRunnable, durationMs)
            }
        }
    }
}
