package org.tactilealert.ui
import androidx.core.net.toUri
import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.*
import org.tactilealert.R
import org.tactilealert.core.haptics.*
import org.tactilealert.data.Identity
import java.time.LocalTime
@Composable fun HomeScreen(go:(String)->Unit) {
 val app=LocalContainer.current;val c by app.config.collectAsState();val connected by app.connected.collectAsState();val last by app.lastAlert.collectAsState();val replay by app.player.replay.collectAsState()
 val healthRevision by app.healthRevision.collectAsState();val alarm by app.alarmActive.collectAsState();val sound by app.soundRunning.collectAsState()
 healthRevision.let { }
 Page(stringResource(R.string.home)) {
  Text(stringResource(R.string.aid_disclaimer))
  Text(stringResource(if(c.listening && connected)R.string.listening_on else R.string.listening_off))
  Text(stringResource(if(app.health.listenerEnabled() && connected && app.health.notifications() && app.player.vibrator.hasVibrator())R.string.health_ready else R.string.health_attention))
  if(alarm)Action(stringResource(R.string.acknowledge)) { app.reminders.acknowledge() }
  if(c.soundWanted && !sound)Action(stringResource(R.string.resume_listening)) { go("sound") }
  Toggle(stringResource(R.string.listening),c.listening) { app.put("listening",!c.listening);if(c.listening)app.player.stop() }
  Text(stringResource(R.string.allow_help))
  Action(stringResource(R.string.live_conversion)) { go("live") }
  Action(stringResource(R.string.replay),replay.isNotEmpty()) { app.replayOrAcknowledge() }
  Toggle(stringResource(R.string.quiet),c.quiet) { app.put("quiet",!c.quiet);if(!c.quiet)app.player.stop() }
  Action(stringResource(R.string.test_vibration)) { app.player.submit(Signatures.get(1)) }
  Action(stringResource(R.string.time_check)) { val t=LocalTime.now();app.feel("%02d %02d".format(t.hour,t.minute)) }
  Action(stringResource(R.string.stop)) { app.player.stop() }
  Text(stringResource(R.string.last_alert,last.ifEmpty { stringResource(R.string.none_yet) }))
  Action(stringResource(R.string.send_sos)) { go("sos_confirm") }
  Action(stringResource(R.string.reminders)) { go("reminders") }
  Action(stringResource(R.string.history)) { go("history") }
  Action(stringResource(R.string.quick_replies)) { go("replies") }
  Action(stringResource(R.string.health)) { go("health") }
  Action(stringResource(R.string.playground)) { go("playground") }
 }
}
@Composable fun HealthScreen(back:()->Unit) {
 val app=LocalContainer.current;var revision by remember { mutableIntStateOf(0) };var openFailed by remember { mutableStateOf(false) };var accessAttempted by rememberSaveable { mutableStateOf(false) }
 val lifecycle=LocalLifecycleOwner.current
 DisposableEffect(lifecycle) { val observer=LifecycleEventObserver { _,e->if(e==Lifecycle.Event.ON_RESUME)revision++ };lifecycle.lifecycle.addObserver(observer);onDispose { lifecycle.lifecycle.removeObserver(observer) } }
 val request=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { revision++ }
 val result by app.selfTest.result.collectAsState();val connected by app.connected.collectAsState()
 revision.let { }
 fun open(intent:Intent) { openFailed=!app.health.open(intent) }
 @Composable fun status(ok:Boolean) { Text(stringResource(if(ok)R.string.ok else R.string.needs_action)) }
 Page(stringResource(R.string.health),back) {
  Text(stringResource(R.string.notification_access));status(app.health.listenerEnabled() && connected);Text(stringResource(R.string.access_reason))
  Action(stringResource(R.string.fix_notification)) { accessAttempted=true;open(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) }
  if(accessAttempted && !app.health.listenerEnabled())Text(stringResource(R.string.restricted_failed))
  Text(stringResource(R.string.restricted_help));Action(stringResource(R.string.app_info)) { open(app.health.appInfo()) }
  Text(stringResource(R.string.post_notifications));status(app.health.notifications());Text(stringResource(R.string.post_reason))
  Action(stringResource(R.string.grant_post)) { if(Build.VERSION.SDK_INT>=33)request.launch(Manifest.permission.POST_NOTIFICATIONS) else open(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE,app.app.packageName)) }
  Text(stringResource(R.string.battery));status(app.health.battery());Text(stringResource(R.string.battery_help))
  Action(stringResource(R.string.fix_battery)) { open(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)) }
  Text(stringResource(R.string.hardware));status(app.player.vibrator.hasVibrator());Text(stringResource(if(app.player.vibrator.hasAmplitudeControl())R.string.amplitude_yes else R.string.amplitude_no))
  Action(stringResource(R.string.test_vibration)) { app.player.submit(Signatures.get(1)) }
  val unreadable=stringResource(R.string.unreadable)
  Text(stringResource(R.string.vibration_status,app.health.intensity("notification_vibration_intensity")?.toString()?:unreadable,app.health.intensity("haptic_feedback_intensity")?.toString()?:unreadable,app.health.filter()))
  Text(stringResource(R.string.dnd_help));Action(stringResource(R.string.sound_settings)) { open(Intent(Settings.ACTION_SOUND_SETTINGS)) }
  Text(stringResource(R.string.exact_alarms));status(app.health.exact());Text(stringResource(R.string.exact_reason))
  Action(stringResource(R.string.fix_exact)) { if(Build.VERSION.SDK_INT>=31)open(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,"package:${app.app.packageName}".toUri())) }
  Text(stringResource(R.string.permission_state,stringResource(R.string.microphone),stringResource(if(app.health.granted(Manifest.permission.RECORD_AUDIO))R.string.ok else R.string.not_enabled)))
  Text(stringResource(R.string.permission_state,stringResource(R.string.location),stringResource(if(app.health.granted(Manifest.permission.ACCESS_FINE_LOCATION))R.string.ok else R.string.not_enabled)))
  Text(stringResource(R.string.permission_state,stringResource(R.string.sms),stringResource(if(app.health.granted(Manifest.permission.SEND_SMS))R.string.ok else R.string.not_enabled)))
  Text(stringResource(R.string.self_test));Text(stringResource(result));Text(stringResource(R.string.test_limits))
  Action(stringResource(R.string.run_self_test)) { app.scope.launch { app.selfTest.run() } }
  if(openFailed)Text(stringResource(R.string.open_failed))
 }
}
@Composable fun AlertsScreen(go:(String)->Unit,back:()->Unit) {
 val app=LocalContainer.current;val identities by app.identities.collectAsState()
 Page(stringResource(R.string.alerts),back) {
  Text(stringResource(R.string.allow_help));Action(stringResource(R.string.add_app)) { go("add") }
  if(identities.isEmpty())Text(stringResource(R.string.none_allowed))
  identities.forEach { i->Action(i.name) { go("identity/${i.id}") } }
 }
}
@Composable fun AddAppScreen(back:()->Unit) {
 val app=LocalContainer.current;var query by rememberSaveable { mutableStateOf("") };var packages by remember { mutableStateOf<List<Pair<String,String>>>(emptyList()) };var selected by remember { mutableStateOf<Pair<String,String>?>(null) };var sender by rememberSaveable { mutableStateOf("") }
 LaunchedEffect(Unit) { packages=withContext(Dispatchers.IO) { val pm=app.app.packageManager
  @Suppress("DEPRECATION") val apps=pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),0)
  apps.map { it.activityInfo.packageName to it.loadLabel(pm).toString() }.filter { it.first!=app.app.packageName }.distinctBy { it.first }.sortedBy { it.second.lowercase() }
 } }
 Page(stringResource(R.string.add_app),back) {
  if(selected==null) { Field(stringResource(R.string.search_apps),query) { query=it };Text(stringResource(R.string.app_visibility))
   packages.filter { it.second.contains(query,true) || it.first.contains(query,true) }.forEach { item -> Action(item.second) { selected=item } }
  } else {
   Text(selected!!.second);Text(stringResource(R.string.sender_help));Field(stringResource(R.string.sender_filter),sender) { sender=it.take(100) }
   Action(stringResource(R.string.cancel)) { selected=null }
   Action(stringResource(R.string.allow_app)) { val item=selected!!;app.scope.launch { app.dao.saveIdentity(Identity(packageName=item.first,name=item.second+if(sender.isBlank())"" else " / $sender",sender=sender.trim()));back() } }
  }
 }
}
@Composable fun IdentityScreen(id:Long,back:()->Unit) {
 val app=LocalContainer.current;val items by app.identities.collectAsState();val original=items.find { it.id==id }
 if(original==null) { Page(stringResource(R.string.identity),back) { Text(stringResource(R.string.loading)) };return }
 var item by remember(original) { mutableStateOf(original) };var confirm by remember { mutableStateOf(false) }
 Page(stringResource(R.string.identity),back) {
  Text(item.name);Toggle(stringResource(R.string.allowed),item.enabled) { item=item.copy(enabled=!item.enabled) }
  listOf("URGENT" to R.string.urgent,"NORMAL" to R.string.normal,"LOW" to R.string.low).forEach { (value,label)->Toggle(stringResource(label),item.priority==value) { item=item.copy(priority=value) } }
  listOf("SIGNAL_ONLY" to R.string.signal_only,"DIGITS_ONLY" to R.string.digits_only,"SHORT_TEXT" to R.string.short_text).forEach { (value,label)->Toggle(stringResource(label),item.mode==value) { item=item.copy(mode=value) } }
  Toggle(stringResource(R.string.auto_summary),item.autoSummary) { item=item.copy(autoSummary=!item.autoSummary,mode=if(!item.autoSummary)"SHORT_TEXT" else item.mode,limit=if(!item.autoSummary)40 else item.limit) }
  Text(stringResource(R.string.summary_help))
  Stepper(stringResource(R.string.text_limit),item.limit.toString(),{item=item.copy(limit=(item.limit-1).coerceAtLeast(0))},{item=item.copy(limit=(item.limit+1).coerceAtMost(40))})
  val names=listOf(R.string.single,R.string.double_pulse,R.string.triple,R.string.heartbeat,R.string.hum,R.string.staccato,R.string.rising,R.string.falling)
  names.forEachIndexed { index,label -> Toggle(stringResource(label),item.signature==index) { item=item.copy(signature=index) };Action(stringResource(R.string.feel_signature,stringResource(label))) { app.player.submit(Signatures.get(index)) } }
  val global by app.config.collectAsState()
  Text(stringResource(R.string.custom_signature_help))
  Action(stringResource(R.string.use_custom_signature),global.customSegments().sumOf { it.onMs+it.offMs }<1500) { item=item.copy(signature=8,customSignature=global.custom) }
  if(item.signature==8) { Text(stringResource(R.string.custom_signature_selected));Action(stringResource(R.string.feel)) { app.player.submit(org.tactilealert.data.Config(custom=item.customSignature).customSegments()) } }
  Toggle(stringResource(R.string.global_encoding),item.encoding=="GLOBAL") { item=item.copy(encoding="GLOBAL") }
  Encoding.entries.forEach { e->Toggle(encodingName(e),item.encoding==e.name) { item=item.copy(encoding=e.name) } }
  Text(stringResource(R.string.override_help))
  Stepper(stringResource(R.string.intensity),item.intensity.toString(),{item=item.copy(intensity=(item.intensity-1).coerceAtLeast(0))},{item=item.copy(intensity=(item.intensity+1).coerceAtMost(10))})
  Stepper(stringResource(R.string.unit_ms),item.unit.toString(),{item=item.copy(unit=if(item.unit<=40)0 else item.unit-10)},{item=item.copy(unit=if(item.unit==0L)40 else (item.unit+10).coerceAtMost(1000))})
  Action(stringResource(R.string.save)) { app.scope.launch { app.dao.saveIdentity(item);back() } }
  if(confirm) { Text(stringResource(R.string.remove_confirm));Action(stringResource(R.string.cancel)) { confirm=false };Action(stringResource(R.string.confirm_remove)) { app.scope.launch { app.dao.deleteIdentity(id);back() } } }
  else Action(stringResource(R.string.remove)) { confirm=true }
 }
}
@Composable fun BasicSettings(go:(String)->Unit,back:()->Unit) {
 val app=LocalContainer.current;val c by app.config.collectAsState()
 Page(stringResource(R.string.settings),back) {
  listOf("dark" to R.string.dark,"light" to R.string.light,"system" to R.string.system).forEach { (key,label)->Toggle(stringResource(label),c.theme==key) { app.put("theme",key) } }
  Stepper(stringResource(R.string.text_size),"${(c.scale*100).toInt()}%",{app.put("scale",(c.scale-.1f).coerceAtLeast(1f))},{app.put("scale",(c.scale+.1f).coerceAtMost(2f))})
  Encoding.entries.forEach { e->Toggle(encodingName(e),c.encoding==e) { app.put("encoding",e.name) } }
  Stepper(stringResource(R.string.unit_ms),c.unit.toString(),{app.put("unit",(c.unit-10).coerceAtLeast(40))},{app.put("unit",(c.unit+10).coerceAtMost(1000))})
  Stepper(stringResource(R.string.intensity),c.intensity.toString(),{app.put("intensity",(c.intensity-1).coerceAtLeast(1))},{app.put("intensity",(c.intensity+1).coerceAtMost(10))})
  Stepper(stringResource(R.string.alert_gap),c.alertGap.toString(),{app.put("alertGap",(c.alertGap-100).coerceAtLeast(150))},{app.put("alertGap",(c.alertGap+100).coerceAtMost(1500))})
  Text(stringResource(R.string.alert_gap_help))
  Toggle(stringResource(R.string.resume_interrupted),c.resume) { app.put("resume",!c.resume) }
  Action(stringResource(R.string.health)) { go("health") };Action(stringResource(R.string.calibration)) { go("calibration") };Action(stringResource(R.string.setup)) { go("onboarding") }
  ExtendedSettings(go)
  Text(stringResource(R.string.privacy));Text(stringResource(R.string.indian_unavailable));Text(stringResource(R.string.aid_disclaimer))
 }
}
@Composable fun Onboarding(go:(String)->Unit,finish:()->Unit) {
 val app=LocalContainer.current;var step by rememberSaveable { mutableIntStateOf(1) };val result by app.selfTest.result.collectAsState();val c by app.config.collectAsState();val identities by app.identities.collectAsState()
 LaunchedEffect(step) { if(step==7)app.scope.launch { app.selfTest.run() } }
 Page(stringResource(R.string.setup_step,step),if(step>1)({step--})else null) {
  when(step) {
   1 -> { Text(stringResource(R.string.helper_welcome));Text(stringResource(R.string.aid_disclaimer)) }
   2 -> { Text(stringResource(R.string.access_reason));Text(stringResource(R.string.restricted_help));Action(stringResource(R.string.health)) { go("health") } }
   3 -> { Text(stringResource(R.string.battery_help));Action(stringResource(R.string.health)) { go("health") } }
   4 -> { Text(stringResource(R.string.theme_setup));listOf("dark" to R.string.dark,"light" to R.string.light,"system" to R.string.system).forEach { (key,label)->Toggle(stringResource(label),c.theme==key) { app.put("theme",key) } };Stepper(stringResource(R.string.text_size),"${(c.scale*100).toInt()}%",{app.put("scale",(c.scale-.1f).coerceAtLeast(1f))},{app.put("scale",(c.scale+.1f).coerceAtMost(2f))}) }
   5 -> { Text(stringResource(if(c.calibrated)R.string.calibrated else R.string.calibration_help));Action(stringResource(R.string.calibration)) { go("calibration") } }
   6 -> { Text(stringResource(R.string.allow_help));Action(stringResource(R.string.alerts)) { go("alerts") } }
   7 -> { Text(stringResource(result));Action(stringResource(R.string.run_self_test)) { app.scope.launch { app.selfTest.run() } };Text(stringResource(R.string.setup_summary,identities.size,c.unit.toInt(),c.intensity));Text(stringResource(R.string.test_limits));Toggle(stringResource(R.string.listening),c.listening) { app.put("listening",!c.listening) } }
  }
  if(step<7)Action(stringResource(R.string.next)) { step++ } else Action(stringResource(R.string.finish_setup),onClick=finish)
 }
}
