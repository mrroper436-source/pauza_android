package com.pauza.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

/**
 * The only foreground-app detection path in Pauza.
 * Android window-transition events identify the active app; no UsageStats polling
 * or SYSTEM_ALERT_WINDOW permission is used.
 */
class BlockAccessibilityService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var foregroundPackage: String? = null
    private var sentHomeForPackage: String? = null
    // Keep the block latched after HOME changes the foreground package to the launcher.
    private var blockedPackage: String? = null
    private var blockingView: android.view.View? = null
    private val windowManager by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }

    private val scheduleBoundaryCheck = object : Runnable {
        override fun run() {
            applyPolicy()
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceInfo = serviceInfo.apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOWS_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            notificationTimeout = 50
            flags = 0
            packageNames = null
        }
        prefs().edit()
            .putBoolean("accessibility_connected", true)
            .putLong("accessibility_connected_at", System.currentTimeMillis())
            .apply()
        handler.removeCallbacks(scheduleBoundaryCheck)
        handler.post(scheduleBoundaryCheck)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        if (event == null) return
        if (event.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED &&
            event.eventType != AccessibilityEvent.TYPE_WINDOWS_CHANGED) return

        val pkg = event.packageName?.toString()?.takeIf { it.isNotBlank() } ?: return
        // Ignore our own overlay and Android's system UI events.
        if (pkg == packageName || pkg == "com.android.systemui") return

        foregroundPackage = pkg
        prefs().edit()
            .putString("last_detected_package", pkg)
            .putLong("last_detected_at", System.currentTimeMillis())
            .putInt("last_accessibility_event", event.eventType)
            .apply()

        val isBlocked = Schedule.enabled(this) &&
            Schedule.active(this) &&
            pkg in Schedule.packages(this)

        if (isBlocked) {
            blockedPackage = pkg
            if (sentHomeForPackage != pkg) {
                sentHomeForPackage = pkg
                // Move the selected app behind the launcher, then keep the warning latched
                // even though the next accessibility event will be from the launcher.
                performGlobalAction(GLOBAL_ACTION_HOME)
            }
        }
        applyPolicy()
    }

    private fun prefs() = getSharedPreferences("pauza", MODE_PRIVATE)

    private fun applyPolicy() {
        val active = Schedule.enabled(this) && Schedule.active(this)
        if (!active) {
            blockedPackage = null
            sentHomeForPackage = null
        } else {
            // Also catch the case where the schedule starts while a selected app
            // is already open (there may be no new window event at that boundary).
            val current = foregroundPackage
            if (blockedPackage == null && current != null &&
                current in Schedule.packages(this)) {
                blockedPackage = current
                if (sentHomeForPackage != current) {
                    sentHomeForPackage = current
                    performGlobalAction(GLOBAL_ACTION_HOME)
                }
            }
        }
        val shouldBlock = active && blockedPackage != null
        prefs().edit()
            .putBoolean("last_policy_should_block", shouldBlock)
            .putBoolean("last_schedule_active", active)
            .putString("latched_blocked_package", blockedPackage)
            .apply()
        if (shouldBlock) showBlockingScreen() else hideBlockingScreen()
    }

    private fun showBlockingScreen() {
        if (blockingView != null) return
        val density = resources.displayMetrics.density
        fun dp(value: Int) = (value * density).toInt()
        val view = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(30), dp(30), dp(30), dp(30))
            setBackgroundColor(Color.rgb(28, 25, 36))
            isClickable = true
            isFocusable = true
            addView(TextView(this@BlockAccessibilityService).apply {
                text = "ПАУЗА"
                textSize = 14f
                gravity = Gravity.CENTER
                setTextColor(Color.rgb(205, 190, 245))
                typeface = android.graphics.Typeface.DEFAULT_BOLD
            })
            addView(TextView(this@BlockAccessibilityService).apply {
                text = "Сейчас время сделать перерыв"
                textSize = 28f
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                setPadding(0, dp(18), 0, dp(10))
                typeface = android.graphics.Typeface.DEFAULT_BOLD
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
                    // Acknowledge this block and return to the launcher. Opening the
                    // selected app again during the schedule will trigger a new block.
                    foregroundPackage = null
                    blockedPackage = null
                    sentHomeForPackage = null
                    prefs().edit().remove("latched_blocked_package")
                        .putBoolean("last_policy_should_block", false).apply()
                    hideBlockingScreen()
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
            blockingView = view
            prefs().edit().putBoolean("overlay_visible", true).remove("overlay_error").apply()
        } catch (e: Exception) {
            prefs().edit()
                .putBoolean("overlay_visible", false)
                .putString("overlay_error", e.javaClass.simpleName + ": " + (e.message ?: ""))
                .apply()
            blockingView = null
        }
    }

    private fun hideBlockingScreen() {
        val view = blockingView ?: return
        try { windowManager.removeView(view) } catch (_: Exception) { }
        blockingView = null
        prefs().edit().putBoolean("overlay_visible", false).apply()
    }

    override fun onInterrupt() {
        hideBlockingScreen()
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        handler.removeCallbacks(scheduleBoundaryCheck)
        prefs().edit().putBoolean("accessibility_connected", false).apply()
        hideBlockingScreen()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        handler.removeCallbacks(scheduleBoundaryCheck)
        prefs().edit().putBoolean("accessibility_connected", false).apply()
        hideBlockingScreen()
        super.onDestroy()
    }
}
