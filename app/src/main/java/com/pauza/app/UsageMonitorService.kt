package com.pauza.app

import android.app.AppOpsManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView

class UsageMonitorService : Service() {
    private val handler = Handler(Looper.getMainLooper())
    private var lastQuery = 0L
    private var lastForegroundEvent = 0L
    private var foregroundPackage: String? = null
    private var panel: android.view.View? = null
    private val windowManager by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }

    private fun dp(value: Int) = (value * resources.displayMetrics.density).toInt()

    private fun hasUsageAccess(): Boolean = try {
        val ops = getSystemService(APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= 29) {
            ops.unsafeCheckOpNoThrow("android:get_usage_stats", android.os.Process.myUid(), packageName)
        } else {
            @Suppress("DEPRECATION")
            ops.checkOpNoThrow("android:get_usage_stats", android.os.Process.myUid(), packageName)
        }
        mode == AppOpsManager.MODE_ALLOWED
    } catch (_: Exception) { false }

    private val poll = object : Runnable {
        override fun run() {
            if (!Schedule.enabled(this@UsageMonitorService) ||
                Schedule.packages(this@UsageMonitorService).isEmpty() ||
                !hasUsageAccess() || !Settings.canDrawOverlays(this@UsageMonitorService)) {
                hidePanel()
                getSharedPreferences("pauza", 0).edit().putBoolean("monitor_running", false).apply()
                stopSelf()
                return
            }
            updateForegroundApp()
            val pkg = foregroundPackage
            val shouldBlock = Schedule.active(this@UsageMonitorService) &&
                pkg != null && pkg != packageName && pkg !in SYSTEM_EXCLUDED &&
                pkg in Schedule.packages(this@UsageMonitorService)

            getSharedPreferences("pauza", 0).edit()
                .putBoolean("monitor_running", true)
                .putString("last_foreground_package", pkg ?: "")
                .putLong("last_foreground_at", lastForegroundEvent)
                .putBoolean("schedule_active_now", Schedule.active(this@UsageMonitorService))
                .putBoolean("selected_app_foreground", shouldBlock)
                .apply()

            if (shouldBlock) showPanel() else hidePanel()
            handler.postDelayed(this, 500L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this) || !hasUsageAccess()) {
            stopSelf()
            return
        }
        createNotificationChannel()
        val builder = if (Build.VERSION.SDK_INT >= 26)
            Notification.Builder(this, "pauza_monitor")
        else @Suppress("DEPRECATION") Notification.Builder(this)
        startForeground(41, builder.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Пауза активна")
            .setContentText("Проверка выбранных приложений по расписанию")
            .setOngoing(true).build())

        // Перечитываем события с небольшим перекрытием, чтобы не терять
        // переключения приложений из-за задержек планировщика Android.
        lastQuery = System.currentTimeMillis() - 30_000L
        updateForegroundApp()
        handler.post(poll)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel("pauza_monitor", "Работа Паузы",
                NotificationManager.IMPORTANCE_LOW)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun updateForegroundApp() {
        val now = System.currentTimeMillis()
        val manager = getSystemService(USAGE_STATS_SERVICE) as UsageStatsManager
        try {
            // Окно перекрытия 3 секунды: поздно доставленные события не пропадут.
            val from = maxOf(0L, minOf(lastQuery, now - 3_000L))
            val events = manager.queryEvents(from, now)
            val event = UsageEvents.Event()
            var newestPackage: String? = null
            var newestTime = lastForegroundEvent
            while (events != null && events.hasNextEvent()) {
                events.getNextEvent(event)
                val resumed = if (Build.VERSION.SDK_INT >= 29) {
                    event.eventType == UsageEvents.Event.ACTIVITY_RESUMED
                } else {
                    @Suppress("DEPRECATION")
                    event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                }
                if (resumed && event.timeStamp >= newestTime && !event.packageName.isNullOrBlank()) {
                    newestTime = event.timeStamp
                    newestPackage = event.packageName
                }
            }
            if (newestPackage != null) {
                foregroundPackage = newestPackage
                lastForegroundEvent = newestTime
            }
            lastQuery = now
        } catch (_: Exception) {
            // Не сбрасываем последнее известное приложение при временной ошибке UsageStats.
            lastQuery = now - 3_000L
        }
    }

    private fun showPanel() {
        if (panel != null || !Settings.canDrawOverlays(this)) return
        val view = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(30), dp(30), dp(30), dp(30))
            setBackgroundColor(Color.rgb(28, 25, 36))
            isClickable = true
            isFocusable = true
            addView(TextView(this@UsageMonitorService).apply {
                text = "ПАУЗА"
                textSize = 13f
                gravity = Gravity.CENTER
                setTextColor(Color.rgb(205, 190, 245))
                typeface = android.graphics.Typeface.DEFAULT_BOLD
            })
            addView(TextView(this@UsageMonitorService).apply {
                text = "Сейчас время сделать перерыв"
                textSize = 29f
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                setPadding(0, dp(16), 0, dp(8))
                typeface = android.graphics.Typeface.DEFAULT_BOLD
            })
            addView(TextView(this@UsageMonitorService).apply {
                text = Schedule.message(this@UsageMonitorService)
                textSize = 17f
                gravity = Gravity.CENTER
                setTextColor(Color.rgb(225, 222, 232))
                setPadding(0, dp(12), 0, dp(28))
            })
            addView(Button(this@UsageMonitorService).apply {
                text = "На главный экран"
                textSize = 16f
                setOnClickListener {
                    hidePanel()
                    val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    startActivity(home)
                }
            })
        }
        val type = if (Build.VERSION.SDK_INT >= 26)
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        else @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        val params = WindowManager.LayoutParams(-1, -1, type,
            WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN, PixelFormat.TRANSLUCENT)
            .apply { gravity = Gravity.CENTER }
        try {
            windowManager.addView(view, params)
            panel = view
        } catch (_: Exception) { }
    }

    private fun hidePanel() {
        val current = panel ?: return
        try { windowManager.removeView(current) } catch (_: Exception) { }
        panel = null
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int) = START_STICKY

    override fun onDestroy() {
        handler.removeCallbacks(poll)
        hidePanel()
        getSharedPreferences("pauza", 0).edit().putBoolean("monitor_running", false).apply()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private val SYSTEM_EXCLUDED = setOf("com.android.systemui", "android")
    }
}
