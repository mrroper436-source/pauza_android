package com.pauza.app

import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.AccessibilityServiceInfo
import android.content.Context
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

class BlockAccessibilityService : AccessibilityService() {
    private val handler = Handler(Looper.getMainLooper())
    private var foregroundPackage: String? = null
    private var blockingView: android.view.View? = null
    private val windowManager by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }

    private val scheduleCheck = object : Runnable {
        override fun run() {
            val selected = foregroundPackage?.let { it in Schedule.packages(this@BlockAccessibilityService) } == true
            if (Schedule.enabled(this@BlockAccessibilityService) &&
                Schedule.active(this@BlockAccessibilityService) && selected) {
                showBlockingScreen()
            } else {
                hideBlockingScreen()
            }
            handler.postDelayed(this, 1000L)
        }
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        serviceInfo = serviceInfo.apply {
            eventTypes = AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED or
                AccessibilityEvent.TYPE_WINDOWS_CHANGED
            feedbackType = AccessibilityServiceInfo.FEEDBACK_GENERIC
            notificationTimeout = 0
            flags = 0
        }
        handler.removeCallbacks(scheduleCheck)
        handler.post(scheduleCheck)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val pkg = event?.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui") return
        foregroundPackage = pkg
        val shouldBlock = Schedule.enabled(this) &&
            Schedule.active(this) && pkg in Schedule.packages(this)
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
        } catch (_: Exception) {
            blockingView = null
        }
    }

    private fun hideBlockingScreen() {
        val view = blockingView ?: return
        try { windowManager.removeView(view) } catch (_: Exception) { }
        blockingView = null
    }

    override fun onInterrupt() {
        hideBlockingScreen()
    }

    override fun onUnbind(intent: android.content.Intent?): Boolean {
        handler.removeCallbacks(scheduleCheck)
        hideBlockingScreen()
        return super.onUnbind(intent)
    }

    override fun onDestroy() {
        handler.removeCallbacks(scheduleCheck)
        hideBlockingScreen()
        super.onDestroy()
    }
}