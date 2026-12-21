package com.pauza.app

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import java.util.Calendar

/**
 * Restores the usage monitor after reboot and maintains the minute schedule tick.
 */
class ScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        schedule(context)
        if (intent?.action == Intent.ACTION_BOOT_COMPLETED &&
            Schedule.enabled(context) && Schedule.packages(context).isNotEmpty()) {
            val serviceIntent = Intent(context, UsageMonitorService::class.java)
            try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(serviceIntent)
                } else {
                    context.startService(serviceIntent)
                }
            } catch (_: Exception) {
                // The user can restart monitoring from the app if Android blocks boot startup.
            }
        }
    }

    companion object {
        fun schedule(context: Context) {
            val alarm = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
            val intent = Intent(context, ScheduleReceiver::class.java)
                .setAction("com.pauza.app.TICK")
            val pending = PendingIntent.getBroadcast(
                context, 71, intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarm.cancel(pending)

            if (!Schedule.enabled(context) || Schedule.packages(context).isEmpty()) return

            val next = Calendar.getInstance().apply {
                add(Calendar.MINUTE, 1)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis

            if (Build.VERSION.SDK_INT >= 23) {
                alarm.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, next, pending)
            } else {
                alarm.set(AlarmManager.RTC_WAKEUP, next, pending)
            }
        }
    }
}