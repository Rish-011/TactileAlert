package org.tactilealert.ui
import androidx.core.net.toUri
import android.app.RemoteInput
import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.stringResource
import kotlinx.coroutines.*
import org.tactilealert.R
import org.tactilealert.data.*
import java.time.*
import java.time.format.DateTimeFormatter
@Composable fun HistoryScreen(back:()->Unit) {
 val app=LocalContainer.current;val c by app.config.collectAsState();val entries by app.dao.history().collectAsState(emptyList());val error by app.historyError.collectAsState()
 var clear by remember { mutableStateOf(false) };var decoded by remember { mutableStateOf<List<String?>>(emptyList()) }
 LaunchedEffect(entries) { decoded=withContext(Dispatchers.IO) { entries.map { entry->runCatching { val j=app.vault.decrypt(entry.encrypted);"${j.getString("source")} / ${j.getString("type")} / ${Instant.ofEpochMilli(j.getLong("time")).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))}" }.getOrNull() } } }
 Page(stringResource(R.string.history),back) {
  Text(stringResource(R.string.history_help));Toggle(stringResource(R.string.history),c.history) { app.put("history",!c.history) }
  if(error)Text(stringResource(R.string.history_error))
  if(entries.isEmpty())Text(stringResource(R.string.no_history))
  decoded.forEach { Text(it?:stringResource(R.string.history_locked)) }
  if(clear) { Text(stringResource(R.string.clear_confirm));Action(stringResource(R.string.cancel)) { clear=false };Action(stringResource(R.string.confirm_clear)) { app.scope.launch { app.dao.clearHistory();clear=false } } }
  else Action(stringResource(R.string.clear_history),entries.isNotEmpty()) { clear=true }
 }
}
@Composable fun RepliesScreen(back:()->Unit) {
 val app=LocalContainer.current;val targets by app.replies.collectAsState();var selected by remember { mutableStateOf<String?>(null) };var phrase by rememberSaveable { mutableStateOf("") };var status by remember { mutableIntStateOf(0) };var confirm by remember { mutableStateOf(false) }
 Page(stringResource(R.string.quick_replies),back) {
  Text(stringResource(R.string.reply_help))
  if(targets.isEmpty())Text(stringResource(R.string.no_reply_targets))
  targets.forEach { t->Toggle(t.source,selected==t.key) { selected=t.key;confirm=false } }
  val target=targets.find { it.key==selected }
  if(target!=null) {
   if(target.action==null)Text(stringResource(R.string.no_reply_support)) else {
    listOf(R.string.reply_ok,R.string.reply_help_me,R.string.reply_later).forEach { id->val text=stringResource(id);Toggle(text,phrase==text) { phrase=text;confirm=false } }
    if(confirm) {
     Text(stringResource(R.string.reply_confirm,phrase,target.source));Action(stringResource(R.string.cancel)) { confirm=false }
     Action(stringResource(R.string.send_reply)) {
      status=runCatching { val action=target.action;val inputs=action.remoteInputs.filter { it.allowFreeFormInput }.toTypedArray();val results=Bundle();inputs.forEach { results.putCharSequence(it.resultKey,phrase) };val intent=Intent();RemoteInput.addResultsToIntent(inputs,intent,results);RemoteInput.setResultsSource(intent,RemoteInput.SOURCE_FREE_FORM_INPUT);action.actionIntent.send(app.app,0,intent);R.string.reply_sent }.getOrDefault(R.string.reply_failed);confirm=false
     }
    } else Action(stringResource(R.string.review_reply),phrase.isNotEmpty()) { confirm=true }
   }
  }
  if(status!=0)Text(stringResource(status))
 }
}
@Composable fun RemindersScreen(back:()->Unit) {
 val app=LocalContainer.current;val items by app.dao.reminders().collectAsState(emptyList());val active by app.alarmActive.collectAsState()
 var label by rememberSaveable { mutableStateOf("") };var hour by rememberSaveable { mutableIntStateOf(9) };var minute by rememberSaveable { mutableIntStateOf(0) };var failure by remember { mutableStateOf(false) };var remove by remember { mutableStateOf<Long?>(null) }
 Page(stringResource(R.string.reminders),back) {
  Text(stringResource(R.string.aid_disclaimer));Text(stringResource(R.string.reminders_help))
  if(active)Action(stringResource(R.string.acknowledge)) { app.reminders.acknowledge() }
  Field(stringResource(R.string.reminder_name),label) { label=it.take(80) }
  Stepper(stringResource(R.string.hour),hour.toString(),{hour=(hour+23)%24},{hour=(hour+1)%24})
  Stepper(stringResource(R.string.minute),minute.toString(),{minute=(minute+59)%60},{minute=(minute+1)%60})
  Action(stringResource(R.string.save_reminder),label.isNotBlank()) { app.scope.launch {
   if(!app.health.exact()) { failure=true;return@launch }
   val item=Reminder(label=label.trim(),hour=hour,minute=minute);val id=app.dao.saveReminder(item);failure=!app.reminders.schedule(item.copy(id=id));if(failure)app.dao.deleteReminder(id)else label=""
  } }
  if(failure)Text(stringResource(R.string.reminder_failed))
  Action(stringResource(R.string.fix_exact)) { if(android.os.Build.VERSION.SDK_INT>=31)app.health.open(Intent(android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,"package:${app.app.packageName}".toUri())) }
  items.forEach { item ->
   Text("${item.label} / ${"%02d:%02d".format(item.hour,item.minute)}")
   Toggle(stringResource(R.string.enabled),item.enabled) { app.scope.launch { val changed=item.copy(enabled=!item.enabled);if(changed.enabled) { failure=!app.reminders.schedule(changed);if(failure)return@launch } else app.reminders.cancel(item.id);app.dao.saveReminder(changed) } }
   Action(stringResource(R.string.remove_reminder)) { remove=item.id }
  }
  if(remove!=null) { Text(stringResource(R.string.remove_reminder_confirm));Action(stringResource(R.string.cancel)) { remove=null };Action(stringResource(R.string.confirm_remove)) { val id=remove!!;app.scope.launch { app.reminders.cancel(id);app.dao.deleteReminder(id);remove=null } } }
 }
}
@Composable fun ExtendedSettings(go:(String)->Unit) {
 val app=LocalContainer.current;val c by app.config.collectAsState();var status by remember { mutableIntStateOf(0) };var pending by remember { mutableStateOf<Map<String,Any>?>(null) }
 val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri->if(uri!=null)app.scope.launch { status=withContext(Dispatchers.IO) { runCatching { app.app.contentResolver.openOutputStream(uri,"wt")!!.bufferedWriter().use { it.write(SettingsFiles.export(app.config.value)) };R.string.file_saved }.getOrDefault(R.string.file_failed) } } }
 val import=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri->if(uri!=null)app.scope.launch { runCatching { withContext(Dispatchers.IO) { app.app.contentResolver.openInputStream(uri)!!.bufferedReader().use { reader->val chars=CharArray(65537);var read=0;while(read<chars.size) { val n=reader.read(chars,read,chars.size-read);if(n<0)break;read+=n };require(read<=65536);SettingsFiles.parse(String(chars,0,read)) } } }.onSuccess { pending=it }.onFailure { status=R.string.file_invalid } } }
 Stepper(stringResource(R.string.long_ratio),c.ratio.toString(),{app.put("ratio",(c.ratio-1).coerceAtLeast(2))},{app.put("ratio",(c.ratio+1).coerceAtMost(4))})
 listOf(Triple("gap",R.string.intra_gap,c.gap),Triple("symbol",R.string.symbol_gap,c.symbol),Triple("cell",R.string.cell_gap,c.cell),Triple("word",R.string.word_gap,c.word)).forEach { (key,label,value)->Stepper(stringResource(label),value.toString(),{app.put(key,(value-1).coerceAtLeast(1))},{app.put(key,(value+1).coerceAtMost(20))}) }
 Text(stringResource(R.string.export_help));Action(stringResource(R.string.export_settings)) { export.launch("TactileAlert-settings.json") };Action(stringResource(R.string.import_settings)) { import.launch(arrayOf("application/json","text/plain")) }
 if(pending!=null) { Text(stringResource(R.string.import_confirm));Action(stringResource(R.string.cancel)) { pending=null };Action(stringResource(R.string.confirm_import)) { val values=pending!!;app.scope.launch { values.forEach { (key,value)->app.preferences.put(key,value) };pending=null;status=R.string.file_imported } } }
 if(status!=0)Text(stringResource(status))
 Text(stringResource(R.string.language_help));Action(stringResource(R.string.hindi_unavailable),false) { };Action(stringResource(R.string.telugu_unavailable),false) { }
 Action(stringResource(R.string.volume_replay)) { go("volume") }
 Action(stringResource(R.string.sound_alerts)) { go("sound") };Action(stringResource(R.string.sos_settings)) { go("sos") };Action(stringResource(R.string.diagnostics)) { go("diagnostics") }
 Action(stringResource(R.string.history)) { go("history") };Action(stringResource(R.string.quick_replies)) { go("replies") };Action(stringResource(R.string.reminders)) { go("reminders") };Action(stringResource(R.string.about)) { go("about") }
}
@Composable fun AboutScreen(back:()->Unit) {
 val app=LocalContainer.current;var licenses by remember { mutableStateOf("") };var show by remember { mutableStateOf(false) }
 LaunchedEffect(show) { if(show)licenses=withContext(Dispatchers.IO) { listOf("THIRD_PARTY_APACHE_LICENSE.txt","THIRD_PARTY_ONNX_LICENSE.txt").joinToString("\n\n") { app.app.assets.open("licenses/$it").bufferedReader().use { r->r.readText() } } } }
 Page(stringResource(R.string.about),back) { Text(stringResource(R.string.about_text));Text(stringResource(R.string.licenses));Text(stringResource(R.string.aid_disclaimer));Action(stringResource(R.string.read_licenses)) { show=!show };if(show)Text(licenses) }
}
