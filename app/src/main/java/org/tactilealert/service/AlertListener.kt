package org.tactilealert.service
import android.app.Notification
import android.content.ComponentName
import android.service.notification.*
import org.tactilealert.TactileApp
import org.tactilealert.core.extract.Normalized
class AlertListener:NotificationListenerService() {
 private val app get()=(application as TactileApp).container
 override fun onListenerConnected() { app.connected.value=true }
 override fun onListenerDisconnected() { app.connected.value=false;requestRebind(ComponentName(this,AlertListener::class.java)) }
 override fun onNotificationPosted(sbn:StatusBarNotification) {
  if(sbn.packageName==packageName) { if(sbn.id==SelfTest.TEST_ID)app.selfTest.received(sbn.notification.extras.getString("tactile_test"));return }
  app.incoming(NotificationNormalizer.normalize(sbn),sbn.key,sbn.notification)
 }
 override fun onNotificationRemoved(sbn:StatusBarNotification) { app.replies.value=app.replies.value.filter { it.key!=sbn.key } }
}
object NotificationNormalizer {
 fun normalize(sbn:StatusBarNotification):Normalized {
  val n=sbn.notification;val e=n.extras
  val latest=androidx.core.app.NotificationCompat.MessagingStyle.extractMessagingStyleFromNotification(n)?.messages?.lastOrNull()
  val sender=latest?.person?.name?.toString() ?: e.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
  val text=latest?.text?.toString() ?: e.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString()?.takeIf { it.isNotBlank() } ?: e.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
  return Normalized(sbn.packageName,sender.take(200),text.take(4096),n.category.orEmpty(),sbn.isOngoing,n.flags and Notification.FLAG_GROUP_SUMMARY != 0,e.containsKey(Notification.EXTRA_PROGRESS) && e.getInt(Notification.EXTRA_PROGRESS_MAX)>0 || n.category==Notification.CATEGORY_PROGRESS,sbn.postTime)
 }
}
data class ReplyTarget(val key:String,val source:String,val action:Notification.Action?)
