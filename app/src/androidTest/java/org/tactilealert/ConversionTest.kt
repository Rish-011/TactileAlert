package org.tactilealert
import android.app.Notification
import android.os.SystemClock
import androidx.compose.ui.test.*
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.unit.dp
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.junit4.accessibility.enableAccessibilityChecks
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.tactilealert.core.extract.Normalized
import org.tactilealert.data.Identity
import org.tactilealert.summary.LocalSummarizer
import org.tactilealert.core.summary.MessageSummary

@OptIn(ExperimentalTestApi::class)
class ConversionTest {
 @get:Rule val rule=createAndroidComposeRule<MainActivity>()
 @Test fun realModelSelectsOriginalSentenceOffline() {
  val text="The meeting has moved to Friday at 5 pm in room 12. Please bring the signed report to the meeting so everyone can review it together. The meeting is important because the report must be approved before the deadline. You can call me if you have any questions about the room or the report."
  val started=SystemClock.elapsedRealtime()
  val result=runBlocking { LocalSummarizer(InstrumentationRegistry.getInstrumentation().targetContext).summarize(text) }
  assertTrue(result.isNotBlank());assertTrue(result.length<=180);assertTrue(MessageSummary.sentences(text).any { it.startsWith(result) })
  android.util.Log.i("TactilePerformance","Local model cold summary ms=${SystemClock.elapsedRealtime()-started}")
 }
 @Test fun immediateNotificationAndForegroundConversion() {
  val app=(rule.activity.application as TactileApp).container;val original=app.config.value
  var fixture=0L
  try {
   runBlocking { fixture=app.dao.saveIdentity(Identity(packageName="org.test.speed",name="Speed test"));app.preferences.put("listening",true);app.preferences.put("quiet",false) }
   rule.waitUntil(15000) { app.config.value.listening && app.identities.value.any { it.id==fixture } }
   rule.waitForIdle()
   rule.runOnIdle { app.player.stop();app.setForeground(true) }
   // stop() intentionally leaves the configured separation; test after that pause.
   Thread.sleep(300)
   rule.runOnIdle { app.incoming(Normalized("org.test.speed","Tester","Your OTP is 4821","msg",postedAt=System.currentTimeMillis()),"speed",Notification()) }
   rule.waitUntil(10000) { app.conversions.value.any { it.ruleId==fixture } }
   val conversion=app.conversions.value.last()
   rule.waitUntil(3000) { app.player.starts.value.containsKey(conversion.alertId) }
   val delay=app.player.starts.value.getValue(conversion.alertId)-conversion.receivedAt
   assertTrue("Idle intake should request vibration within 500 ms, observed $delay",delay<500)
   assertEquals("4821",conversion.body);assertEquals("Your OTP is 4821",conversion.original)
   android.util.Log.i("TactilePerformance","Idle listener-to-vibrator ms=$delay")
   rule.enableAccessibilityChecks()
   rule.onNodeWithText("Exact text sent to the encoder").performScrollTo().assertExists()
   rule.onNodeWithText("4821").assertExists()
   rule.onAllNodes(hasClickAction()).fetchSemanticsNodes().indices.forEach { rule.onAllNodes(hasClickAction())[it].assertHeightIsAtLeast(72.dp) }
   rule.onNodeWithText("Live message conversion").performScrollTo()
   val screenshot=rule.onRoot().captureToImage().asAndroidBitmap()
   java.io.File(rule.activity.getExternalFilesDir(null),"live-conversion.png").outputStream().use { screenshot.compress(android.graphics.Bitmap.CompressFormat.PNG,100,it) }

   rule.onNodeWithText("Stop vibration").performScrollTo().performClick()
   rule.runOnIdle { app.setForeground(false) };assertTrue(app.conversions.value.isEmpty())
  } finally { runBlocking { if(fixture!=0L)app.dao.deleteIdentity(fixture);app.preferences.put("listening",original.listening);app.preferences.put("quiet",original.quiet) };rule.runOnIdle { app.player.stop();app.setForeground(true) } }
 }
 @Test fun summaryToggleUsesRealModelWithoutDelayingIdentity() {
  val app=(rule.activity.application as TactileApp).container;val old=app.config.value;var fixture=0L
  val message="The meeting has moved to Friday at 5 pm in room 12. Please bring the signed report to the meeting so everyone can review it together. The meeting is important because the report must be approved before the deadline. You can call me if you have any questions about the room or the report."
  try {
   runBlocking { fixture=app.dao.saveIdentity(Identity(packageName="org.test.summary",name="Summary test",mode="SHORT_TEXT",limit=40,autoSummary=true));app.preferences.put("listening",true);app.preferences.put("quiet",false) }
   rule.waitUntil(15000) { app.config.value.listening && app.identities.value.any { it.id==fixture } };rule.waitForIdle()
   rule.runOnIdle { app.player.stop();app.setForeground(true) };Thread.sleep(300)
   rule.runOnIdle { app.incoming(Normalized("org.test.summary","Tester",message,"msg"),"summary",Notification()) }
   rule.waitUntil(5000) { app.conversions.value.any { it.ruleId==fixture } }
   val first=app.conversions.value.last()
   assertTrue(app.player.starts.value.getValue(first.alertId)-first.receivedAt<500)
   rule.waitUntil(12000) { app.conversions.value.last().summaryState!=org.tactilealert.data.SummaryState.RUNNING }
   val ready=app.conversions.value.last();assertEquals(org.tactilealert.data.SummaryState.READY,ready.summaryState)
   assertTrue(ready.body.length<=44);assertTrue(ready.summary.startsWith(ready.body.removePrefix("T ")));assertNotNull(ready.contentAlertId)
   rule.runOnIdle {
    app.incoming(Normalized("org.test.summary","Tester",message+" Please reply soon.","msg"),"summary-cancel",Notification())
    app.player.stop()
   }
   rule.waitUntil(12000) { app.conversions.value.last().summaryState!=org.tactilealert.data.SummaryState.RUNNING }
   assertNull("Stopping playback must prevent delayed summary content",app.conversions.value.last().contentAlertId)
   rule.runOnIdle { app.incoming(Normalized("org.test.summary","Tester",message+" Your OTP is 734821.","msg"),"summary-otp",Notification()) }
   rule.waitUntil(5000) { app.conversions.value.last().body=="734821" }
   assertEquals(org.tactilealert.data.SummaryState.NONE,app.conversions.value.last().summaryState)


  } finally { runBlocking { if(fixture!=0L)app.dao.deleteIdentity(fixture);app.preferences.put("listening",old.listening);app.preferences.put("quiet",old.quiet) };rule.runOnIdle { app.player.stop();app.clearConversions() } }
 }
}
