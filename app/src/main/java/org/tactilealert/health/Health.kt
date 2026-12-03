package org.tactilealert.health
import androidx.core.net.toUri
import android.Manifest
import android.app.*
import android.content.*
import android.content.pm.PackageManager
import android.net.Uri
import android.os.*
import android.provider.Settings
import org.tactilealert.AppContainer
import org.tactilealert.service.AlertListener
class Health(private val app:AppContainer) {
 private val context=app.app
 fun granted(permission:String)=context.checkSelfPermission(permission)==PackageManager.PERMISSION_GRANTED
 fun listenerEnabled():Boolean = context.getSystemService(NotificationManager::class.java).isNotificationListenerAccessGranted(ComponentName(context,AlertListener::class.java))
 fun notifications()=context.getSystemService(NotificationManager::class.java).areNotificationsEnabled()
 fun battery()=context.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(context.packageName)
 fun exact()=Build.VERSION.SDK_INT<31 || context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()
 fun filter()=context.getSystemService(NotificationManager::class.java).currentInterruptionFilter
 fun intensity(key:String):Int?=runCatching { Settings.System.getInt(context.contentResolver,key) }.getOrNull()
 fun appInfo()=Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,"package:${context.packageName}".toUri())
 fun open(intent:Intent):Boolean = runCatching { context.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));true }.getOrDefault(false)
 fun grantSet():Set<String> = buildSet { if(listenerEnabled())add("listener");if(notifications())add("post");if(battery())add("battery");if(exact())add("exact");listOf(Manifest.permission.SEND_SMS,Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.RECORD_AUDIO).filter(::granted).forEach(::add) }
}
