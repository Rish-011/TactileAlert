package org.tactilealert.ui
import android.Manifest
import android.app.Activity
import android.content.Intent
import android.os.SystemClock
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.*
import org.tactilealert.R
import org.tactilealert.core.haptics.*
import org.tactilealert.service.*
@Composable fun SoundScreen(back:()->Unit) {
 val app=LocalContainer.current;val c by app.config.collectAsState();val active by app.soundRunning.collectAsState();val error by app.soundError.collectAsState();val last by app.lastSound.collectAsState();var granted by remember { mutableStateOf(app.health.granted(Manifest.permission.RECORD_AUDIO)) }
 val mic=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted=it }
 Page(stringResource(R.string.sound_alerts),back) {
  Text(stringResource(R.string.sound_disclaimer));Text(stringResource(R.string.sound_risk));Text(stringResource(R.string.mic_reason))
  if(!granted)Action(stringResource(R.string.grant_mic)) { mic.launch(Manifest.permission.RECORD_AUDIO) }
  Action(stringResource(if(active)R.string.stop_listening else if(c.soundWanted)R.string.resume_listening else R.string.start_listening),active || granted) {
   if(active) { app.put("soundWanted",false);app.app.stopService(Intent(app.app,SoundService::class.java)) }
   else runCatching { app.app.startForegroundService(Intent(app.app,SoundService::class.java)) }.onFailure { app.soundError.value=R.string.sound_start_failed }
  }
  Text(stringResource(if(active)R.string.sound_active else R.string.sound_inactive));if(error!=0)Text(stringResource(error));if(last!=0)Text(stringResource(R.string.last_sound,stringResource(last)))
  SoundEvents.labels.forEachIndexed { index,label ->
   val name=stringResource(label);Toggle(name,c.soundMask and (1 shl index)!=0) { app.put("soundMask",c.soundMask xor (1 shl index)) }
   val thresholds=c.soundThresholds();val threshold=thresholds[index]
   fun change(delta:Float) { val copy=thresholds.toMutableList();copy[index]=(threshold+delta).coerceIn(.1f,.99f);app.put("thresholds",copy.joinToString(",")) }
   Stepper(stringResource(R.string.confidence,name),"${(threshold*100).toInt()}%",{change(-.05f)},{change(.05f)})
   Action(stringResource(R.string.test_sound_pattern,name)) { app.player.submit(Signatures.get(index)) }
  }
  Text(stringResource(R.string.sound_test_help));Action(stringResource(R.string.name_called_unavailable),false) { }
 }
}
@Composable fun SosSettingsScreen(back:()->Unit) {
 val app=LocalContainer.current;val c by app.config.collectAsState();var phone by rememberSaveable { mutableStateOf(c.sosPhone) };var text by rememberSaveable { mutableStateOf(c.sosText) };var status by remember { mutableIntStateOf(0) };var revision by remember { mutableIntStateOf(0) }
 val sms=rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { revision++ }
 val location=rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { revision++ }
 val picker=rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result -> if(result.resultCode==Activity.RESULT_OK)result.data?.data?.let { uri ->
  runCatching { app.app.contentResolver.query(uri,arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),null,null,null)?.use { cursor -> if(cursor.moveToFirst()) { val number=cursor.getString(0);phone=if(phone.isBlank())number else "$phone,$number" } } }.onFailure { status=R.string.contact_failed }
 } }
 revision.let { }
 Page(stringResource(R.string.sos_settings),back) {
  Text(stringResource(R.string.aid_disclaimer));Text(stringResource(R.string.builtin_sos));Text(stringResource(R.string.sms_reason))
  Field(stringResource(R.string.sos_contacts),phone) { phone=it.take(150) };Action(stringResource(R.string.pick_contact)) { runCatching { picker.launch(Intent(Intent.ACTION_PICK,ContactsContract.CommonDataKinds.Phone.CONTENT_URI)) }.onFailure { status=R.string.contact_failed } }
  Field(stringResource(R.string.sos_text),text) { text=it.take(480) };Text(stringResource(R.string.sos_default_help))
  Action(stringResource(R.string.save_sos)) { status=runCatching { app.sos.phones(phone);app.put("sosPhone",phone);app.put("sosText",text);R.string.sos_saved }.getOrDefault(R.string.invalid_phone) }
  Action(stringResource(R.string.grant_sms)) { sms.launch(Manifest.permission.SEND_SMS) };Text(stringResource(if(app.health.granted(Manifest.permission.SEND_SMS))R.string.ok else R.string.not_enabled))
  Text(stringResource(R.string.location_reason));Toggle(stringResource(R.string.include_location),c.sosLocation) { app.put("sosLocation",!c.sosLocation) }
  if(c.sosLocation) { Action(stringResource(R.string.grant_location)) { location.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION,Manifest.permission.ACCESS_COARSE_LOCATION)) };Text(stringResource(if(app.health.granted(Manifest.permission.ACCESS_FINE_LOCATION))R.string.ok else R.string.not_enabled)) }
  Text(stringResource(R.string.sos_triggers));if(status!=0)Text(stringResource(status))
 }
}
@Composable fun SosConfirmScreen(back:()->Unit) {
 val app=LocalContainer.current;val c by app.config.collectAsState();val status by app.sos.status.collectAsState();val location by app.sos.location.collectAsState();val error by app.sos.errorCode.collectAsState()
 var armedAt by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) };var now by remember { mutableLongStateOf(SystemClock.elapsedRealtime()) };var sent by remember { mutableStateOf(false) };var reviewedText by remember { mutableStateOf(app.sos.preview()) }
 LaunchedEffect(Unit) { if(c.sosLocation)app.sos.locate() }
 LaunchedEffect(armedAt) { while(armedAt>0 && !sent) { now=SystemClock.elapsedRealtime();delay(250) } }
 val valid=runCatching { app.sos.phones(c.sosPhone) }.isSuccess && app.health.granted(Manifest.permission.SEND_SMS)
 Page(stringResource(R.string.send_sos),back) {
  Text(stringResource(R.string.aid_disclaimer));Text(stringResource(R.string.builtin_sos))
  if(!valid)Text(stringResource(R.string.sos_setup_needed))
  Text(stringResource(R.string.sos_recipients,c.sosPhone))
  if(c.sosLocation && location==null)Text(stringResource(R.string.location_missing))
  Action(stringResource(R.string.cancel),onClick=back)
  if(!sent) {
   if(armedAt==0L || now-armedAt>10_000) {
    Text(app.sos.preview());if(armedAt!=0L)Text(stringResource(R.string.sos_expired))
    Action(stringResource(R.string.arm_sos),valid) { reviewedText=app.sos.preview();armedAt=SystemClock.elapsedRealtime();now=armedAt }
   } else {
    Text(reviewedText);Text(stringResource(R.string.sos_window))
    Action(stringResource(R.string.confirm_sos),valid) { if(SystemClock.elapsedRealtime()-armedAt<=10_000) { sent=true;app.sos.send(reviewedText) } }
   }
  } else { Text(stringResource(status));if(error!=0)Text(stringResource(R.string.sms_error_code,error));Action(stringResource(R.string.done),onClick=back) }
 }
}
@Composable fun DiagnosticsScreen(back:()->Unit) {
 val app=LocalContainer.current;val replay by app.player.replay.collectAsState();val result by app.selfTest.result.collectAsState();val c by app.config.collectAsState()
 Page(stringResource(R.string.diagnostics),back) {
  Text(stringResource(R.string.diagnostics_help));Text(stringResource(if(app.player.vibrator.hasVibrator())R.string.motor_yes else R.string.motor_no));Text(stringResource(if(app.player.vibrator.hasAmplitudeControl())R.string.amplitude_yes else R.string.amplitude_no))
  Text(if(result==R.string.test_not_run && c.selfTestSaved.isNotBlank())c.selfTestSaved else stringResource(result))
  replay.takeLast(10).reversed().forEach { alert -> Text(stringResource(R.string.alert_id,alert.id.toString()));Text(alert.segments.joinToString("\n") { "${it.onMs} / ${it.offMs} / ${it.amplitude}" });Action(stringResource(R.string.replay_id,alert.id.toString())) { app.player.replayById(alert.id) } }
 }
}
