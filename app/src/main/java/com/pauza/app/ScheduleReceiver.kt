package com.pauza.app
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import java.util.Calendar
class ScheduleReceiver:BroadcastReceiver(){
 override fun onReceive(context:Context,intent:Intent?){schedule(context)}
 companion object { fun schedule(c:Context){ val am=c.getSystemService(Context.ALARM_SERVICE) as AlarmManager; val i=Intent(c,ScheduleReceiver::class.java).setAction("com.pauza.app.TICK"); val pi=PendingIntent.getBroadcast(c,71,i,PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE); am.cancel(pi); val t=Calendar.getInstance().apply{add(Calendar.MINUTE,1);set(Calendar.SECOND,0);set(Calendar.MILLISECOND,0)}.timeInMillis; if(android.os.Build.VERSION.SDK_INT>=23) am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP,t,pi) else am.set(AlarmManager.RTC_WAKEUP,t,pi) } }
}
