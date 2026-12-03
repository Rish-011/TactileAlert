package org.tactilealert.service
import android.accessibilityservice.AccessibilityService
import android.view.KeyEvent
import android.view.accessibility.AccessibilityEvent
import android.os.SystemClock
import kotlinx.coroutines.*
import org.tactilealert.TactileApp
class VolumeReplayService:AccessibilityService() {
 private val app get()=(application as TactileApp).container
 private var last=0L
 private var consumeUp=false
 private var observer:Job?=null
 override fun onServiceConnected() { observer=app.scope.launch { app.preferences.flow.collect { if(!it.volumeReplay)disableSelf() } } }
 override fun onAccessibilityEvent(event:AccessibilityEvent?) { /* No events are requested or inspected. */ }
 override fun onInterrupt() { }
 override fun onKeyEvent(event:KeyEvent):Boolean {
  if(!app.config.value.volumeReplay || event.keyCode!=KeyEvent.KEYCODE_VOLUME_DOWN)return false
  if(event.action==KeyEvent.ACTION_UP) { val consume=consumeUp;consumeUp=false;return consume }
  if(event.action!=KeyEvent.ACTION_DOWN || event.repeatCount!=0)return false
  val now=SystemClock.elapsedRealtime()
  if(last>0 && now-last<=450) { last=0;consumeUp=true;app.replayOrAcknowledge();return true }
  last=now;return false
 }
 override fun onDestroy() { observer?.cancel();super.onDestroy() }
}
