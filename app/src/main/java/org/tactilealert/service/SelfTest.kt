package org.tactilealert.service
import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.os.Build
import androidx.work.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.tactilealert.*
import org.tactilealert.R
import org.tactilealert.core.haptics.*
import java.util.UUID
import java.util.concurrent.TimeUnit
class SelfTest(private val app:AppContainer) {
 companion object { const val TEST_ID=9401;const val CHANNEL="self_test" }
 val result=MutableStateFlow(R.string.test_not_run)
 private var token:String?=null
 private var running=false
 private val manager=app.app.getSystemService(NotificationManager::class.java)
 init { manager.createNotificationChannel(NotificationChannel(CHANNEL,app.app.getString(R.string.self_test),NotificationManager.IMPORTANCE_LOW).apply { enableVibration(false);setSound(null,null);lockscreenVisibility=Notification.VISIBILITY_SECRET }) }
 fun received(received:String?) { if(received!=null && received==token) app.player.submit(Signatures.get(1),Priority.NORMAL,"self-test",received) }
 suspend fun run():Boolean {
  if(running)return false
  running=true
  try {
   result.value=R.string.test_running
   if(Build.VERSION.SDK_INT>=33 && app.app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) { result.value=R.string.test_permission;return false }
   if(!app.connected.value) { result.value=R.string.test_listener;return false }
   val nonce=UUID.randomUUID().toString();token=nonce
   val extras=android.os.Bundle().apply { putString("tactile_test",nonce) }
   manager.notify(TEST_ID,Notification.Builder(app.app,CHANNEL).setSmallIcon(R.drawable.ic_tactile).setContentTitle(app.app.getString(R.string.self_test)).setContentText(app.app.getString(R.string.test_notice)).setExtras(extras).setVisibility(Notification.VISIBILITY_SECRET).build())
   val played=withTimeoutOrNull(12_000) { app.player.replay.first { items->items.any { it.fingerprint==nonce } };true } ?: false
   result.value=if(played)R.string.test_pass else R.string.test_fail
   
   return played
  } finally { if(result.value in listOf(R.string.test_fail,R.string.test_listener,R.string.test_permission))fault();manager.cancel(TEST_ID);token=null;running=false;app.put("selfTest",app.app.getString(result.value)) }
 }
 fun fault() {
  app.player.submit(Signatures.get(5),Priority.NORMAL,"fault")
  if(Build.VERSION.SDK_INT<33 || app.app.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS)==PackageManager.PERMISSION_GRANTED) {
   val pending=PendingIntent.getActivity(app.app,91,Intent(app.app,MainActivity::class.java).putExtra("route","health"),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
   manager.notify(9402,Notification.Builder(app.app,CHANNEL).setSmallIcon(R.drawable.ic_tactile).setContentTitle(app.app.getString(R.string.test_fail)).setContentText(app.app.getString(R.string.open_health)).setContentIntent(pending).setAutoCancel(true).build())
  }
 }
 fun schedule() { WorkManager.getInstance(app.app).enqueueUniquePeriodicWork("daily-self-test",ExistingPeriodicWorkPolicy.KEEP,PeriodicWorkRequestBuilder<SelfTestWorker>(1,TimeUnit.DAYS).setInitialDelay(1,TimeUnit.DAYS).build()) }
}
class SelfTestWorker(context:Context,params:WorkerParameters):CoroutineWorker(context,params) {
 override suspend fun doWork():Result { val app=(applicationContext as TactileApp).container
  return withContext(Dispatchers.Main) { app.preferences.flow.first();app.selfTest.run();Result.success() }
 }
}
