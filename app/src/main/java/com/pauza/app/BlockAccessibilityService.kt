package com.pauza.app
import android.accessibilityservice.AccessibilityService
import android.graphics.PixelFormat
import android.view.Gravity
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
class BlockAccessibilityService:AccessibilityService(){
 private var panel:android.view.View?=null
 override fun onAccessibilityEvent(event:AccessibilityEvent?){
  val pkg=event?.packageName?.toString() ?: return
  if(pkg==packageName || pkg=="com.android.systemui") return
  val system=try { val f=packageManager.getApplicationInfo(pkg,0).flags; (f and android.content.pm.ApplicationInfo.FLAG_SYSTEM)!=0 || (f and android.content.pm.ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)!=0 } catch(_:Exception){true}
  if(!system && pkg in Schedule.packages(this) && Schedule.active(this)) show() else hide()
 }
 private fun show(){ if(panel!=null)return
  val v=LinearLayout(this).apply{orientation=1;gravity=Gravity.CENTER;setPadding(48,48,48,48);setBackgroundColor(0xFF17212B.toInt())
   addView(TextView(this@BlockAccessibilityService).apply{text="Пауза";textSize=30f;gravity=Gravity.CENTER;setTextColor(-1)})
   addView(TextView(this@BlockAccessibilityService).apply{text=Schedule.message(this@BlockAccessibilityService);textSize=18f;gravity=Gravity.CENTER;setTextColor(-1);setPadding(0,32,0,32)})
   addView(Button(this@BlockAccessibilityService).apply{text="На главный экран";setOnClickListener{hide();performGlobalAction(GLOBAL_ACTION_HOME)}})
  }
  val lp=WindowManager.LayoutParams(-1,-1,WindowManager.LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,PixelFormat.TRANSLUCENT).apply{gravity=Gravity.CENTER}
  try{(getSystemService(WINDOW_SERVICE) as WindowManager).addView(v,lp);panel=v}catch(_:Exception){}
 }
 private fun hide(){val v=panel?:return;try{(getSystemService(WINDOW_SERVICE) as WindowManager).removeView(v)}catch(_:Exception){};panel=null}
 override fun onInterrupt(){hide()}
 override fun onDestroy(){hide();super.onDestroy()}
}
