package com.pauza.app

import android.app.AlarmManager
import android.app.AppOpsManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import java.util.Calendar

class ScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        val shouldRun = Schedule.enabled(context) &&
            Schedule.packages(context).isNotEmpty() &&
            hasUsageAccess(context) && Settings.canDrawOverlays(context)

        schedule(context)
        if (!shouldRun) {
            context.stopService(Intent(context, UsageMonitorService::class.java))
            return
        }

        try {
            val service = Intent(context, UsageMonitorService::class.java)
            if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(service)
            else context.startService(service)
        } catch (_: Exception) { }
    }

    companion object {
        private fun hasUsageAccess(context: Context): Boolean {
            return try {
                val ops = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
                val mode = if (Build.VERSION.SDK_INT >= 29) {
                    ops.unsafeCheckOpNoThrow(
                        "android:get_usage_stats", android.os.Process.myUid(), context.packageName
                    )
                } else {
                    @Suppress("DEPRECATION")
                    ops.checkOpNoThrow(
                        "android:get_usage_stats", android.os.Process.myUid(), context.packageName
                    )
                }
                mode == AppOpsManager.MODE_ALLOWED
            } catch (_: Exception) { false }
        }

        fun schedule(context: Context) {
            val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, ScheduleReceiver::class.java)
                .setAction("com.pauza.app.TICK")
            val pending = PendingIntent.getBroadcast(context, 71, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
            alarm.cancel(pending)

            if (!Schedule.enabled(context) || Schedule.packages(context).isEmpty() ||
                !hasUsageAccess(context) || !Settings.canDrawOverlays(context)) {
                return
            }

            val next = Calendar.getInstance().apply {
                add(Calendar.MINUTE, 1)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
            if (Build.VERSION.SDK_INT >= 23)
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pending)
            else alarm.set(AlarmManager.RTC_WAKEUP, next, pending)
        }
    }
}
