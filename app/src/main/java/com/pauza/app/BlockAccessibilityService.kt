package com.pauza.app

import android.accessibilityservice.AccessibilityService
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/**
 * Detects foreground app changes directly from Android accessibility events.
 * It does not retrieve window text or the view hierarchy.
 */
class BlockAccessibilityService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var foregroundPackage: String? = null
    private var panel: View? = null
    private val windowManager by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private val reevaluate = object : Runnable {
        override fun run() {
            evaluateCurrentApp()
            handler.postDelayed(this, 500L)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        val prefs = getSharedPreferences("pauza", 0)
        if (!prefs.getBoolean("accessibility_disclosure_accepted", false)) {
            prefs.edit()
                .putBoolean("accessibility_service_connected", false)
                .putString("accessibility_last_error", "Требуется согласие пользователя в приложении «Пауза».")
                .apply()
            disableSelf()
            return
        }
        prefs.edit()
            .putBoolean("accessibility_service_connected", true)
            .putString("accessibility_last_error", "")
            .apply()
        handler.removeCallbacks(reevaluate)
        handler.post(reevaluate)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return

        // Our overlay can itself generate events. Keep the app underneath it.
        if (pkg == packageName) return

        foregroundPackage = pkg
        getSharedPreferences("pauza", 0).edit()
            .putString("accessibility_last_package", pkg)
            .apply()
        evaluateCurrentApp()
    }

    private fun evaluateCurrentApp() {
        val pkg = foregroundPackage
        val blocked = pkg != null &&
            pkg != packageName &&
            pkg in Schedule.packages(this) &&
            Schedule.active(this)

        getSharedPreferences("pauza", 0).edit()
            .putBoolean("accessibility_service_connected", true)
            .putString("accessibility_last_package", pkg ?: "")
            .putBoolean("accessibility_should_block", blocked)
            .apply()

        if (blocked) showPanel() else hidePanel()
    }

    private fun showPanel() {
        if (panel != null) return

        val view = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(28), dp(28), dp(28), dp(28))
            setBackgroundColor(Color.rgb(28, 25, 36))
            isClickable = true
            isFocusable = true

            addView(TextView(this@BlockAccessibilityService).apply {
                text = "ПАУЗА"
                textSize = 13f
                gravity = Gravity.CENTER
                setTextColor(Color.rgb(205, 190, 245))
                typeface = Typeface.DEFAULT_BOLD
            })

            addView(TextView(this@BlockAccessibilityService).apply {
                text = "Сейчас время сделать перерыв"
                textSize = 28f
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                setPadding(0, dp(16), 0, dp(8))
                typeface = Typeface.DEFAULT_BOLD
            })

            addView(TextView(this@BlockAccessibilityService).apply {
                text = Schedule.message(this@BlockAccessibilityService)
                textSize = 17f
                gravity = Gravity.CENTER
                setTextColor(Color.rgb(225, 222, 232))
                setPadding(0, dp(12), 0, dp(28))
            })

            addView(Button(this@BlockAccessibilityService).apply {
                text = "На главный экран"
                textSize = 16f
                setOnClickListener {
                    hidePanel()
                    performGlobalAction(GLOBAL_ACTION_HOME)
                }
            })
        }

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply { gravity = Gravity.CENTER }

        try {
            windowManager.addView(view, params)
            panel = view
            getSharedPreferences("pauza", 0).edit()
                .putString("accessibility_last_error", "")
                .putBoolean("accessibility_overlay_visible", true)
                .apply()
        } catch (error: Exception) {
            panel = null
            getSharedPreferences("pauza", 0).edit()
                .putString(
                    "accessibility_last_error",
                    error.javaClass.simpleName + ": " + (error.message ?: "")
                )
                .putBoolean("accessibility_overlay_visible", false)
                .apply()
        }
    }

    private fun hidePanel() {
        val current = panel ?: return
        try {
            windowManager.removeView(current)
        } catch (_: Exception) {
        }
        panel = null
        getSharedPreferences("pauza", 0).edit()
            .putBoolean("accessibility_overlay_visible", false)
            .apply()
    }

    override fun onInterrupt() {
        hidePanel()
    }

    override fun onDestroy() {
        handler.removeCallbacks(reevaluate)
        hidePanel()
        getSharedPreferences("pauza", 0).edit()
            .putBoolean("accessibility_service_connected", false)
            .apply()
        super.onDestroy()
    }
}
