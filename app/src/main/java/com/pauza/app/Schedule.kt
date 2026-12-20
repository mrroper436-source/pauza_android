package com.pauza.app
import android.content.Context
import java.util.Calendar
object Schedule {
 private fun p(c:Context)=c.getSharedPreferences("pauza",0)
 fun start(c:Context)=p(c).getInt("start",1350)
 fun end(c:Context)=p(c).getInt("end",420)
 fun enabled(c:Context)=p(c).getBoolean("enabled",false)
 fun packages(c:Context)=p(c).getStringSet("packages", emptySet())?.toSet() ?: emptySet()
 fun message(c:Context)=p(c).getString("message","Сейчас время сделать паузу. Вернись позже.") ?: "Сейчас время сделать паузу. Вернись позже."
 fun save(c:Context,s:Int,e:Int,on:Boolean,apps:Set<String>,msg:String) { p(c).edit().putInt("start",s).putInt("end",e).putBoolean("enabled",on).putStringSet("packages",apps.toSet()).putString("message",msg).apply(); ScheduleReceiver.schedule(c) }
 fun active(c:Context):Boolean { if(!enabled(c)) return false; val n=Calendar.getInstance().let { it.get(Calendar.HOUR_OF_DAY)*60+it.get(Calendar.MINUTE) }; val s=start(c); val e=end(c); return if(s==e) true else if(s<e) n>=s && n<e else n>=s || n<e }
}
