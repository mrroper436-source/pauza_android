package com.pauza.app

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build

class ScheduleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (Schedule.enabled(context) && Schedule.packages(context).isNotEmpty()) {
            try {
                val service = Intent(context, UsageMonitorService::class.java)
                if (Build.VERSION.SDK_INT >= 26) context.startForegroundService(service)
                else context.startService(service)
            } catch (_: Exception) { }
        }
    }
}