package com.pauza.app
import android.app.Activity
import android.app.AlertDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.view.ViewGroup
import android.widget.*
class MainActivity:Activity(){
 private var s=1350; private var e=420; private var on=false; private val apps=mutableSetOf<String>()
 private lateinit var msg:EditText; private lateinit var info:TextView; private lateinit var sb:Button; private lateinit var eb:Button
 private fun dp(n:Int)=(n*resources.displayMetrics.density).toInt()
 override fun onCreate(b:Bundle?){super.onCreate(b);s=Schedule.start(this);e=Schedule.end(this);on=Schedule.enabled(this);apps.addAll(Schedule.packages(this))
  val root=LinearLayout(this).apply{orientation=1;setPadding(dp(20),dp(20),dp(20),dp(20))}
  val sc=ScrollView(this);val body=LinearLayout(this).apply{orientation=1};sc.addView(body);root.addView(sc,LinearLayout.LayoutParams(-1,0,1f))
  body.addView(TextView(this).apply{text="Пауза";textSize=30f})
  sb=Button(this).apply{setOnClickListener{time(true)}};body.addView(sb)
  eb=Button(this).apply{setOnClickListener{time(false)}};body.addView(eb)
  body.addView(Button(this).apply{text="Выбрать приложения";setOnClickListener{choose()}})
  msg=EditText(this).apply{hint="Текст предупреждения";minLines=2;setText(Schedule.message(this@MainActivity))};body.addView(msg)
  val check=CheckBox(this).apply{text="Защита по расписанию";isChecked=on;setOnCheckedChangeListener{_,v->on=v}};body.addView(check)
  body.addView(Button(this).apply{text="Сохранить настройки";setOnClickListener{Schedule.save(this@MainActivity,s,e,on,apps,msg.text.toString());refresh();Toast.makeText(this@MainActivity,"Сохранено",Toast.LENGTH_SHORT).show()}})
  body.addView(Button(this).apply{text="Настройки специальных возможностей";setOnClickListener{startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))}})
  info=TextView(this).apply{setPadding(0,dp(12),0,0)};body.addView(info);setContentView(root);refresh()
 }
 private fun refresh(){sb.text="Начало: %02d:%02d".format(s/60,s%60);eb.text="Окончание: %02d:%02d".format(e/60,e%60);val a=Settings.Secure.getString(contentResolver,Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)?.contains("$packageName/.BlockAccessibilityService")==true;info.text="Выбрано приложений: ${apps.size}\nСлужба специальных возможностей: ${if(a) "включена" else "выключена"}"}
 private fun time(first:Boolean){val v=if(first)s else e;TimePickerDialog(this,{_,h,m->if(first)s=h*60+m else e=h*60+m;refresh()},v/60,v%60,true).show()}
 private fun choose(){val pm=packageManager;val list=pm.getInstalledApplications(0).filter{ai->pm.getLaunchIntentForPackage(ai.packageName)!=null&&ai.packageName!=packageName&&(ai.flags and 1)==0&&(ai.flags and android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)==0}.sortedBy{pm.getApplicationLabel(it).toString().lowercase()};val labels=list.map{pm.getApplicationLabel(it).toString()}.toTypedArray();val checked=BooleanArray(list.size){apps.contains(list[it].packageName)}
  AlertDialog.Builder(this).setTitle("Выберите приложения").setMultiChoiceItems(labels,checked){_,i,v->if(v)apps.add(list[i].packageName) else apps.remove(list[i].packageName)}.setPositiveButton("Готово",null).show()
 }
}
