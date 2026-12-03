package org.tactilealert.service
import android.app.*
import android.content.*
import android.content.pm.ServiceInfo
import android.os.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.first
import org.tactilealert.*
import org.tactilealert.R
import org.tactilealert.core.haptics.*
import org.tactilealert.data.Reminder
import java.time.*
class Reminders(private val app:AppContainer) {
 private val alarms=app.app.getSystemService(AlarmManager::class.java)
 private fun pending(id:Long)=PendingIntent.getBroadcast(app.app,id.toInt(),Intent(app.app,ReminderReceiver::class.java).putExtra("id",id),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
 fun schedule(item:Reminder):Boolean {
  if(!app.health.exact())return false
  return runCatching {
   val now=ZonedDateTime.now();var at=now.withHour(item.hour).withMinute(item.minute).withSecond(0).withNano(0);if(!at.isAfter(now))at=at.plusDays(1)
   val show=PendingIntent.getActivity(app.app,item.id.toInt(),Intent(app.app,MainActivity::class.java).putExtra("route","reminders"),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
   alarms.setAlarmClock(AlarmManager.AlarmClockInfo(at.toInstant().toEpochMilli(),show),pending(item.id));true
  }.getOrDefault(false)
 }
 fun cancel(id:Long) { alarms.cancel(pending(id)) }
 fun acknowledge() { app.app.stopService(Intent(app.app,ReminderService::class.java));app.alarmActive.value=false;app.player.stop() }
 suspend fun restore() { app.dao.enabledReminders().forEach { schedule(it) } }
}
class ReminderReceiver:BroadcastReceiver() {
 override fun onReceive(context:Context,intent:Intent) {
  val app=(context.applicationContext as TactileApp).container;val pending=goAsync()
  app.scope.launch { try {
   val item=app.dao.enabledReminders().find { it.id==intent.getLongExtra("id",-1) } ?: return@launch
   if(!app.health.exact())return@launch
   app.reminders.schedule(item)
   runCatching { context.startForegroundService(Intent(context,ReminderService::class.java)) }.onFailure { app.selfTest.fault() }
  } finally { pending.finish() } }
 }
}
class RebootReceiver:BroadcastReceiver() {
 override fun onReceive(context:Context,intent:Intent) {
  if(intent.action !in listOf(Intent.ACTION_BOOT_COMPLETED,Intent.ACTION_TIME_CHANGED,Intent.ACTION_TIMEZONE_CHANGED,AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED))return
  val app=(context.applicationContext as TactileApp).container;val pending=goAsync()
  app.scope.launch { try { app.reminders.restore()
   if(app.preferences.flow.first().soundWanted) {
    val nm=context.getSystemService(NotificationManager::class.java)
    nm.createNotificationChannel(NotificationChannel("resume_sound",context.getString(R.string.sound_alerts),NotificationManager.IMPORTANCE_DEFAULT))
    if(android.os.Build.VERSION.SDK_INT<33 || context.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)==android.content.pm.PackageManager.PERMISSION_GRANTED) {
     val open=PendingIntent.getActivity(context,802,Intent(context,MainActivity::class.java).putExtra("route","sound"),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
     nm.notify(802,Notification.Builder(context,"resume_sound").setSmallIcon(R.drawable.ic_tactile).setContentTitle(context.getString(R.string.resume_listening)).setContentText(context.getString(R.string.resume_sound_help)).setContentIntent(open).setAutoCancel(true).build())
    }
   }
  } finally { pending.finish() } }
 }
}
class ReminderService:Service() {
 private var job:Job?=null
 private val app get()=(application as TactileApp).container
 override fun onBind(intent:Intent?)=null
 override fun onStartCommand(intent:Intent?,flags:Int,startId:Int):Int {
  val nm=getSystemService(NotificationManager::class.java)
  nm.createNotificationChannel(NotificationChannel("reminders",getString(R.string.reminders),NotificationManager.IMPORTANCE_HIGH).apply { setSound(null,null);enableVibration(false) })
  val open=PendingIntent.getActivity(this,800,Intent(this,MainActivity::class.java).putExtra("route","reminders"),PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
  val notification=Notification.Builder(this,"reminders").setSmallIcon(R.drawable.ic_tactile).setContentTitle(getString(R.string.reminder_active)).setContentText(getString(R.string.open_to_ack)).setContentIntent(open).setOngoing(true).setCategory(Notification.CATEGORY_ALARM).build()
  if(Build.VERSION.SDK_INT>=34)startForeground(800,notification,ServiceInfo.FOREGROUND_SERVICE_TYPE_SYSTEM_EXEMPTED) else startForeground(800,notification)
  app.alarmActive.value=true
  if(job==null)job=app.scope.launch { var level=3
   while(isActive) {
    app.player.submit(Signatures.get(3,Timing(intensity=level).amplitude),Priority.URGENT,"reminder")
    delay(5000);level=(level+1).coerceAtMost(10)
   }
  }
  return START_NOT_STICKY
 }
 override fun onDestroy() { job?.cancel();app.alarmActive.value=false;app.player.stop();super.onDestroy() }
}
