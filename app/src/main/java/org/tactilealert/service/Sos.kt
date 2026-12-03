package org.tactilealert.service
import androidx.core.content.edit
import android.annotation.SuppressLint
import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.location.*
import android.os.*
import android.telephony.SmsManager
import android.service.quicksettings.TileService
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import org.tactilealert.*
import org.tactilealert.R
import org.tactilealert.core.haptics.*
import java.util.UUID
import kotlin.coroutines.resume
class Sos(private val app:AppContainer) {
 val status=MutableStateFlow(R.string.sos_not_sent)
 val errorCode=MutableStateFlow(0)
 val location=MutableStateFlow<Location?>(null)
 private val tracking=app.app.getSharedPreferences("sms_results",Context.MODE_PRIVATE)
 init { if(tracking.contains("batch"))status.value=when { tracking.getBoolean("failed",false)->R.string.sos_send_failed;tracking.getInt("remaining",0)>0->R.string.sos_sending;else->R.string.sos_sent } }
 fun phones(raw:String):List<String> = raw.split(',','\n').map { it.trim().replace(" ","").replace("-","") }.filter { it.isNotBlank() }.also { require(it.size in 1..5 && it.all { number->Regex("\\+?[0-9]{7,15}").matches(number) }) }.distinct()
 suspend fun locate() {
  if(app.app.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION)!=PackageManager.PERMISSION_GRANTED) { location.value=null;return }
  val manager=app.app.getSystemService(LocationManager::class.java)
  val last=try { listOf(LocationManager.GPS_PROVIDER,LocationManager.NETWORK_PROVIDER).mapNotNull { provider->manager.getLastKnownLocation(provider) }.filter { System.currentTimeMillis()-it.time in 0..300_000 }.maxByOrNull { it.time } } catch(_:SecurityException) { null }
  location.value=last
  val fresh=withTimeoutOrNull(10_000) { suspendCancellableCoroutine<Location?> { continuation ->
   val cancellation=CancellationSignal();continuation.invokeOnCancellation { cancellation.cancel() }
   try { val provider=if(manager.isProviderEnabled(LocationManager.GPS_PROVIDER))LocationManager.GPS_PROVIDER else LocationManager.NETWORK_PROVIDER
    manager.getCurrentLocation(provider,cancellation,app.app.mainExecutor) { loc->if(continuation.isActive)continuation.resume(loc) }
   } catch(_:SecurityException) { if(continuation.isActive)continuation.resume(null) }
   catch(_:IllegalArgumentException) { if(continuation.isActive)continuation.resume(null) }
  } }
  if(fresh!=null)location.value=fresh
 }
 fun preview():String {
  val c=app.config.value;val text=c.sosText.ifBlank { app.app.getString(R.string.default_sos) };val loc=location.value
  return text + if(c.sosLocation && loc!=null && System.currentTimeMillis()-loc.time in 0..300_000) "\nhttps://maps.google.com/?q=${loc.latitude},${loc.longitude}" else ""
 }
 fun send(reviewedText:String) {
  if(!app.health.granted(Manifest.permission.SEND_SMS)) { fail(R.string.sms_denied);return }
  try {
   val recipients=phones(app.config.value.sosPhone)
   val sms=app.app.getSystemService(SmsManager::class.java) ?: error("SMS unavailable")
   val parts=sms.divideMessage(reviewedText);val batch=UUID.randomUUID().toString()
   // Persist counts, never message contents, so callbacks survive process recreation.
   tracking.edit(commit=true) { clear();putString("batch",batch);putInt("remaining",parts.size*recipients.size);putBoolean("failed",false) }
   status.value=R.string.sos_sending;errorCode.value=0
   recipients.forEachIndexed { r,phone ->
    val sent=ArrayList<PendingIntent>()
    parts.indices.forEach { part->val token="$batch:$r:$part";val intent=Intent(app.app,SmsResultReceiver::class.java).setAction(token).putExtra("batch",batch).putExtra("token",token)
     sent.add(PendingIntent.getBroadcast(app.app,token.hashCode(),intent,PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)) }
    sms.sendMultipartTextMessage(phone,null,parts,sent,null)
   }
  } catch(_:SecurityException) { fail(R.string.sms_denied) }
  catch(_:Exception) { tracking.edit(commit=true) { putBoolean("failed",true) };fail(R.string.sos_send_failed) }
 }
 @Synchronized fun result(intent:Intent,result:Int) {
  val batch=intent.getStringExtra("batch")?:return;val token=intent.getStringExtra("token")?:return
  if(batch!=tracking.getString("batch",null) || tracking.getBoolean(token,false))return
  val failed=tracking.getBoolean("failed",false) || result!=Activity.RESULT_OK
  val remaining=(tracking.getInt("remaining",1)-1).coerceAtLeast(0)
  tracking.edit(commit=true) { putBoolean(token,true);putInt("remaining",remaining);putBoolean("failed",failed) }
  if(result!=Activity.RESULT_OK) { errorCode.value=result;fail(when(result) { SmsManager.RESULT_ERROR_RADIO_OFF->R.string.sms_radio_off;SmsManager.RESULT_ERROR_NO_SERVICE->R.string.sms_no_service;else->R.string.sos_send_failed }) }
  else if(remaining==0 && !failed) { status.value=R.string.sos_sent;app.player.submit(listOf(Segment(180,120,255),Segment(180,120,255),Segment(500,500,255)),Priority.URGENT,"sos-result") }
 }
 private fun fail(message:Int) { status.value=message;app.player.submit(List(4){Segment(450,180,255)},Priority.URGENT,"sos-failed") }
}
class SmsResultReceiver:BroadcastReceiver() { override fun onReceive(context:Context,intent:Intent) { (context.applicationContext as TactileApp).container.sos.result(intent,resultCode) } }
class SosTile:TileService() {
 // Intent overload is required on API 30–33; the PendingIntent overload is used on 34+.
 @SuppressLint("StartActivityAndCollapseDeprecated")
 override fun onClick() { super.onClick();val intent=Intent(this,MainActivity::class.java).putExtra("route","sos_confirm").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
  if(Build.VERSION.SDK_INT>=34)startActivityAndCollapse(PendingIntent.getActivity(this,880,intent,PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)) else @Suppress("DEPRECATION") startActivityAndCollapse(intent)
 }
}
