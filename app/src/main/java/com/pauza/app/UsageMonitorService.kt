package com.pauza.app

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
    private var foregroundPackage: String? = null
    private var panel: android.view.View? = null
    private val windowManager by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }

    private val poll = object : Runnable {
        override fun run() {
            if (!Schedule.enabled(this@UsageMonitorService) ||
                Schedule.packages(this@UsageMonitorService).isEmpty()) {
                hidePanel()
                stopSelf()
                return
            }
            updateForegroundApp()
            val pkg = foregroundPackage
            if (Schedule.active(this@UsageMonitorService) && pkg != null &&
                pkg != packageName && pkg in Schedule.packages(this@UsageMonitorService)) {
                showPanel()
            } else hidePanel()
            handler.postDelayed(this, 650L)
        }
    }

    override fun onCreate() {
        super.onCreate()
        if (!Settings.canDrawOverlays(this)) { stopSelf(); return }
        createNotificationChannel()
        val builder = if (Build.VERSION.SDK_INT >= 26)
            Notification.Builder(this, "pauza_monitor")
        else @Suppress("DEPRECATION") Notification.Builder(this)
        startForeground(41, builder.setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle("Пауза активна")
            .setContentText("Проверка выбранных приложений по расписанию")
            .setOngoing(true).build())
        lastQuery = System.currentTimeMillis() - 10_000L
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
            val events = manager.queryEvents(lastQuery, now)
            val event = UsageEvents.Event()
            while (events != null && events.hasNextEvent()) {
                events.getNextEvent(event)
                val resumed = if (Build.VERSION.SDK_INT >= 29)
                    event.eventType == UsageEvents.Event.ACTIVITY_RESUMED ||
                        event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                else {
                    @Suppress("DEPRECATION")
                    event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND
                }
                if (resumed) foregroundPackage = event.packageName
            }
            lastQuery = now - 1200L
        } catch (_: Exception) { }
    }

    private fun showPanel() {
        if (panel != null || !Settings.canDrawOverlays(this)) return
        val view = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(52, 52, 52, 52)
            setBackgroundColor(Color.rgb(23, 33, 43))
            addView(TextView(this@UsageMonitorService).apply {
                text = "Пауза"; textSize = 30f; gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
            })
            addView(TextView(this@UsageMonitorService).apply {
                text = Schedule.message(this@UsageMonitorService)
                textSize = 18f; gravity = Gravity.CENTER
                setTextColor(Color.WHITE); setPadding(0, 32, 0, 32)
            })
            addView(Button(this@UsageMonitorService).apply {
                text = "На главный экран"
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
        try { windowManager.addView(view, params); panel = view } catch (_: Exception) { }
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
        super.onDestroy()
    }
    override fun onBind(intent: Intent?): IBinder? = null
}