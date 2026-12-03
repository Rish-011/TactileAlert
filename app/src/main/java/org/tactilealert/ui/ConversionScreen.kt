package org.tactilealert.ui
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.tactilealert.R
import org.tactilealert.core.haptics.*
import org.tactilealert.data.SummaryState
@Composable fun ConversionScreen(back:()->Unit) {
 val app=LocalContainer.current
 val entries by app.conversions.collectAsState();val starts by app.player.starts.collectAsState();val active by app.player.activeAlert.collectAsState()
 var selected by remember { mutableStateOf<Long?>(null) }
 val entry=entries.find { it.id==selected } ?: entries.lastOrNull()
 Page(stringResource(R.string.live_conversion),back) {
  if(entry==null)Text(stringResource(R.string.live_empty))
  else {
   Text(stringResource(R.string.live_source,entry.source,entry.sender))
   Text(stringResource(R.string.live_exact));Text(entry.body.ifBlank { stringResource(R.string.live_signature_only) })
   Text(stringResource(R.string.live_encoding,encodingName(entry.encoding),entry.timing.unit.toInt(),entry.timing.intensity))
   Text(stringResource(R.string.live_state, stringResource(if(active?.id==entry.alertId || active?.id==entry.contentAlertId) R.string.live_playing else if(starts.containsKey(entry.contentAlertId?:entry.alertId)) R.string.live_started else R.string.live_waiting)))
   var fullMessage by remember(entry.id) { mutableStateOf(false) }
   Text(stringResource(R.string.live_original));Text(if(fullMessage)entry.original else entry.original.take(240))
   if(entry.original.length>240)Action(stringResource(if(fullMessage)R.string.hide_full_message else R.string.show_full_message)) { fullMessage=!fullMessage }
   Text(stringResource(when(entry.summaryState) { SummaryState.NONE->R.string.summary_not_used;SummaryState.RUNNING->R.string.summary_running;SummaryState.READY->R.string.summary_ready;SummaryState.UNAVAILABLE->R.string.summary_failed }))
   if(entry.summary.isNotBlank())Text(entry.summary)
   Toggle(stringResource(R.string.auto_summary),entry.autoSummary) { app.setAutoSummary(entry.ruleId,!entry.autoSummary) }
   Text(stringResource(R.string.summary_help))
   Text(stringResource(R.string.live_duration,entry.segments.sumOf { it.onMs+it.offMs }.toString()))
   Text(stringResource(R.string.live_preparation,(entry.preparedAt-entry.receivedAt).toString()))
   entry.deliveryMs?.let { Text(stringResource(R.string.live_delivery,it.toString())) }
   starts[entry.alertId]?.let { Text(stringResource(R.string.live_start_delay,(it-entry.receivedAt).toString())) }
   starts[entry.contentAlertId]?.let { Text(stringResource(R.string.live_content_delay,(it-entry.receivedAt).toString())) }
   Text(stringResource(R.string.latency_help))
   Action(stringResource(R.string.stop)) { app.player.stop() }
   Action(stringResource(R.string.replay),entry.segments.isNotEmpty()) { app.player.submit(entry.segments) }
   Text(stringResource(R.string.live_signature_steps,entry.signatureCount))
   Text(stringResource(R.string.breakdown))
   when(entry.encoding) {
    Encoding.BRAILLE_SERIAL,Encoding.BRAILLE_COLUMNS->Text(EnglishBraille.translate(entry.body).joinToString(" | ") { c->c?.let { "${it.unicode} ${it.dots.sorted().joinToString(",")}" } ?: " / " })
    Encoding.MORSE->Text(entry.body.uppercase().mapNotNull { MorseEncoder.table[it] }.joinToString(" / "))
    Encoding.COUNT_CODE->Text(stringResource(R.string.digits_only_help))
    Encoding.CUSTOM->Text(stringResource(R.string.custom_help))
   }
   val color=MaterialTheme.colorScheme.primary
   Canvas(Modifier.fillMaxWidth().height(72.dp)) {
    val duration=entry.segments.sumOf { it.onMs+it.offMs }.coerceAtLeast(1);var x=0f
    entry.segments.forEach { s->val end=x+s.onMs.toFloat()/duration*size.width;if(s.onMs>0 && s.amplitude>0)drawLine(color,Offset(x,size.height/2),Offset(end,size.height/2),12f);x=end+s.offMs.toFloat()/duration*size.width }
   }
   Text(stringResource(R.string.timeline_legend));Text(entry.segments.joinToString("\n") { "${it.onMs} / ${it.offMs} / ${it.amplitude}" })
   Action(stringResource(R.string.live_follow)) { selected=null }
   entries.asReversed().forEach { item->Action(stringResource(R.string.live_select,item.id.toString(),item.source)) { selected=item.id } }
   Text(stringResource(R.string.live_privacy))
   Action(stringResource(R.string.live_clear)) { app.clearConversions() }
  }
 }
}
