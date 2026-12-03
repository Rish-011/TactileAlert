package org.tactilealert.ui
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.unit.dp
import androidx.room.withTransaction
import kotlinx.coroutines.launch
import org.tactilealert.R
import org.tactilealert.core.haptics.*
import org.tactilealert.data.Accuracy
@Composable fun TrainingScreen(back:()->Unit) {
 val app=LocalContainer.current;val c by app.config.collectAsState();val scores by app.dao.accuracy().collectAsState(emptyList())
 var mode by rememberSaveable { mutableStateOf("digits") };var target by rememberSaveable { mutableStateOf("") };var responded by rememberSaveable { mutableStateOf(false) };var correct by rememberSaveable { mutableStateOf(false) }
 var unit by rememberSaveable { mutableLongStateOf(c.unit) };var streak by rememberSaveable { mutableIntStateOf(0) };var misses by rememberSaveable { mutableIntStateOf(0) };var played by rememberSaveable { mutableStateOf(false) }
 val signatureLabels=listOf(R.string.single,R.string.double_pulse,R.string.triple,R.string.heartbeat,R.string.hum,R.string.staccato,R.string.rising,R.string.falling)
 val words=stringArrayResource(R.array.training_words).toList()
 fun options():List<String> = when(mode) { "digits"->("1234567890").map { it.toString() };"letters"->('a'..'z').map { it.toString() };"words"->words;else->(0..7).map { it.toString() } }
 val supported=mode=="signatures" || c.encoding!=Encoding.CUSTOM && (c.encoding!=Encoding.COUNT_CODE || mode=="digits")
 fun start() {
  // Prefer items with poorer real accuracy, with random tie-breaking. No synthetic statistics.
  target=options().shuffled().minBy { value->scores.find { it.item=="$mode:${c.encoding}:$value" }?.let { (it.correct+1.0)/(it.attempts+2) } ?: .5 }
  responded=false;played=false
 }
 LaunchedEffect(mode,c.encoding) { target="";responded=false;played=false }
 fun play() { if(mode=="signatures")app.player.submit(Signatures.get(target.toInt())) else app.player.submit(encoder(c.encoding,c.customSegments()).encode(target,c.timing().copy(unit=unit)));played=true }
 fun answer(value:String) {
  if(responded || !played)return
  correct=value==target;responded=true;app.player.stop();app.player.tick(correct)
  if(correct) { streak++;misses=0;if(streak>=5) { unit=(unit-10).coerceAtLeast(40);streak=0 } }
  else { misses++;streak=0;if(misses>=2) { unit=(unit+20).coerceAtMost(1000);misses=0 } }
  val key="$mode:${c.encoding}:$target";val hit=correct
  app.scope.launch { app.database.withTransaction { val old=app.dao.accuracyFor(key)?:Accuracy(key);app.dao.saveAccuracy(old.copy(correct=old.correct+if(hit)1 else 0,attempts=old.attempts+1)) } }
 }
 Page(stringResource(R.string.learn),back) {
  Text(stringResource(R.string.training_help))
  listOf("digits" to R.string.digit_drill,"letters" to R.string.letter_drill,"words" to R.string.word_drill,"signatures" to R.string.signature_drill).forEach { (value,label)->Toggle(stringResource(label),mode==value) { mode=value } }
  Text(stringResource(R.string.current_encoding,encodingName(c.encoding)))
  if(!supported)Text(stringResource(R.string.drill_unavailable))
  Action(stringResource(if(target.isEmpty())R.string.start_drill else R.string.next_drill),supported && (target.isEmpty() || responded)) { start() }
  if(target.isNotEmpty() && supported) {
   Action(stringResource(R.string.play_trial)) { play() }
   if(mode in listOf("digits","letters")) {
    val keys=if(mode=="digits")listOf("1","2","3","4","5","6","7","8","9","","0","") else options()
    keys.chunked(3).forEach { row->Row(horizontalArrangement=Arrangement.spacedBy(16.dp)) { row.forEach { value->Box(Modifier.weight(1f)) { if(value.isNotEmpty())Action(value,played && !responded) { answer(value) } } } } }
   } else options().forEach { value->Action(if(mode=="signatures")stringResource(signatureLabels[value.toInt()]) else value,played && !responded) { answer(value) } }
   if(responded)Text(stringResource(if(correct)R.string.correct_answer else R.string.wrong_answer,if(mode=="signatures")stringResource(signatureLabels[target.toInt()]) else target))
  }
  Text(stringResource(R.string.training_stats,scores.sumOf { it.correct },scores.sumOf { it.attempts }))
  Text(stringResource(R.string.training_unit,unit.toInt()))
  scores.forEach { score ->
   val parts=score.item.split(':');val kind=runCatching { Encoding.valueOf(parts.getOrElse(1){"BRAILLE_SERIAL"}) }.getOrDefault(Encoding.BRAILLE_SERIAL)
   val modeName=stringResource(when(parts.firstOrNull()) { "letters"->R.string.letter_drill;"words"->R.string.word_drill;"signatures"->R.string.signature_drill;else->R.string.digit_drill })
   val value=parts.lastOrNull().orEmpty();val label=if(parts.firstOrNull()=="signatures")stringResource(signatureLabels[value.toIntOrNull()?.coerceIn(0,7)?:0]) else value
   Text(stringResource(R.string.item_stats,"$modeName / ${encodingName(kind)} / $label",score.correct,score.attempts))
  }
 }
}
