package org.tactilealert.ui
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import kotlinx.coroutines.launch
import org.tactilealert.data.Pattern
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import org.tactilealert.R
import org.tactilealert.core.haptics.*
@Composable fun encodingName(e:Encoding):String = stringResource(when(e) { Encoding.BRAILLE_SERIAL->R.string.serial;Encoding.BRAILLE_COLUMNS->R.string.columns;Encoding.MORSE->R.string.morse;Encoding.COUNT_CODE->R.string.count;Encoding.CUSTOM->R.string.custom })
@Composable fun Playground(openCalibration:()->Unit,back:(()->Unit)?=null) {
 val app=LocalContainer.current;val config by app.config.collectAsState();val savedPatterns by app.dao.patterns().collectAsState(emptyList())
 var input by rememberSaveable { mutableStateOf("4821") };var selected by rememberSaveable { mutableStateOf(config.encoding) }
 var custom by rememberSaveable { mutableStateOf(config.custom) };var name by rememberSaveable { mutableStateOf(config.customName) };var error by remember { mutableStateOf(false) }
 val segments=remember(input,selected,config) { encoder(selected,config.customSegments()).encode(input.take(200),config.timing()) }
 Page(stringResource(R.string.playground),back) {
  Text(stringResource(R.string.aid_disclaimer))
  Field(stringResource(R.string.text_digits),input) { input=it.take(200) }
  Encoding.entries.forEach { e -> Toggle(encodingName(e),selected==e) { selected=e } }
  if(selected==Encoding.CUSTOM) {
   Text(stringResource(R.string.custom_help));Field(stringResource(R.string.pattern_name),name) { name=it.take(60) };Field(stringResource(R.string.pattern_entries),custom) { custom=it }
   Action(stringResource(R.string.save_pattern)) { error=runCatching { val list=custom.split(';').map { val x=it.split(',');Segment(x[0].trim().toLong(),x[1].trim().toLong(),255) };CustomEncoder(list);app.put("custom",custom);app.put("customName",name);if(name.isNotBlank())app.scope.launch { app.dao.savePattern(Pattern(name.trim(),custom)) } }.isFailure }
   if(error) Text(stringResource(R.string.invalid_pattern))
   Text(stringResource(R.string.saved_patterns))
   savedPatterns.forEach { pattern->Action(pattern.name) { name=pattern.name;custom=pattern.entries;app.put("customName",pattern.name);app.put("custom",pattern.entries) } }
  }
  Action(stringResource(R.string.feel),segments.isNotEmpty()) { app.player.submit(segments) }
  Action(stringResource(R.string.stop)) { app.player.stop() }
  Stepper(stringResource(R.string.unit_ms),config.unit.toString(),{app.put("unit",(config.unit-10).coerceAtLeast(40))},{app.put("unit",(config.unit+10).coerceAtMost(1000))})
  Action(stringResource(R.string.calibration),onClick=openCalibration)
  Stepper(stringResource(R.string.intensity),config.intensity.toString(),{app.put("intensity",(config.intensity-1).coerceAtLeast(1))},{app.put("intensity",(config.intensity+1).coerceAtMost(10))})
  listOf("dark" to R.string.dark,"light" to R.string.light,"system" to R.string.system).forEach { (key,label) -> Toggle(stringResource(label),config.theme==key) { app.put("theme",key) } }
  Text(stringResource(R.string.breakdown))
  if(selected==Encoding.BRAILLE_SERIAL || selected==Encoding.BRAILLE_COLUMNS) Text(EnglishBraille.translate(input).joinToString(" | ") { c->c?.let { "${it.unicode} ${it.dots.sorted().joinToString(",")}" } ?: " / " })
  if(selected==Encoding.COUNT_CODE) Text(stringResource(R.string.digits_only_help))
  val color=MaterialTheme.colorScheme.primary
  Canvas(Modifier.fillMaxWidth().height(80.dp)) { val duration=segments.sumOf { it.onMs+it.offMs }.coerceAtLeast(1);var x=0f
   segments.forEach { s -> val end=x+s.onMs.toFloat()/duration*size.width;if(s.onMs>0)drawLine(color,Offset(x,size.height/2),Offset(end,size.height/2),12f);x=end+s.offMs.toFloat()/duration*size.width } }
  Text(segments.joinToString("\n") { "${it.onMs} / ${it.offMs} / ${it.amplitude}" })
  Text(stringResource(R.string.timeline_legend))
 }
}
class CalibrationViewModel:ViewModel() { val calibration=Calibration() }
@Composable fun CalibrationScreen(back:()->Unit) {
 val app=LocalContainer.current;val c=viewModel<CalibrationViewModel>().calibration;var revision by remember { mutableIntStateOf(0) };var played by remember { mutableStateOf(false) };var result by remember { mutableStateOf<Boolean?>(null) }
 revision.let { }
 Page(stringResource(R.string.calibration),back) {
  Text(stringResource(R.string.calibration_help))
  if(c.stage==Calibration.Stage.DONE) {
   val rec=c.recommendation();Text(stringResource(R.string.recommendation,rec.unit.toInt(),rec.intensity,encodingName(c.recommendedEncoding())))
   Action(stringResource(R.string.accept)) { app.put("unit",rec.unit);app.put("intensity",rec.intensity);app.put("ratio",rec.longRatio);app.put("gap",rec.intra);app.put("encoding",c.recommendedEncoding().name);app.put("calibrated",true);back() }
  } else {
   Text(stringResource(when(c.stage) { Calibration.Stage.DETECT->R.string.detect_prompt;Calibration.Stage.RATIO->R.string.ratio_prompt;Calibration.Stage.GAP->R.string.gap_prompt;else->R.string.intensity_prompt }))
   Action(stringResource(R.string.play_trial)) { app.player.submit(c.stimulus());played=true }
   fun answer(value:Int) { app.player.stop();result=c.respond(value);app.player.tick(double=result==true);played=false;revision++ }
   if(c.stage==Calibration.Stage.DETECT) { Action(stringResource(R.string.felt),played) { answer(1) };Action(stringResource(R.string.not_felt),played) { answer(0) } }
   else { Action(stringResource(R.string.first),played) { answer(0) };Action(stringResource(R.string.second),played) { answer(1) };if(c.stage==Calibration.Stage.INTENSITY)Action(stringResource(R.string.third),played) { answer(2) } }
   result?.let { Text(stringResource(if(it) R.string.answer_recorded else R.string.try_again)) }
  }
 }
}
